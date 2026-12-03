package com.hms.test;

import com.hms.model.Appointment;
import com.hms.model.Bed;
import com.hms.model.Billing;
import com.hms.model.CleaningTask;
import com.hms.model.Doctor;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.BedService;
import com.hms.service.BillingService;
import com.hms.service.CleaningTaskService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import java.time.LocalDate;
import java.util.List;

/**
 * Exercises each role's workflow end to end through the service layer, in the
 * order a hospital day actually runs.
 * <p>
 * <b>This suite writes.</b> It books, reschedules, dispenses and completes real
 * records, so it must be pointed at a sandbox copy of {@code data/} and refuses
 * to start otherwise - the same guard {@link RunAllTests} uses. Run it with
 * {@code -Dhms.data.dir=/some/scratch/copy}.
 * <p>
 * What it proves is not that a button exists but that the chain of consequences
 * behind it is real: a result entered at the laboratory bench reaches the
 * patient's record, a completed cleaning job releases the bed on the ward board,
 * a dispensed prescription can no longer be dispensed twice.
 */
public final class RoleWorkflowTest {

    private RoleWorkflowTest() { /* utility */ }

    public static void run() {
        receptionWorkflow();
        pharmacyWorkflow();
        laboratoryWorkflow();
        radiologyWorkflow();
        billingWorkflow();
        housekeepingWorkflow();
        maintenanceWorkflow();
    }

    // ------------------------------------------------------------------

    private static void receptionWorkflow() {
        TestHarness.suite("Reception: register, book, reschedule, check in, cancel");

        UserService users = new UserService();
        AppointmentService appointments = new AppointmentService();

        // Register a patient the way the front desk does.
        String id = users.generateUserId();
        Patient walkIn = new Patient(id, "deskpatient", "desk1234",
                "Desk Registered Patient", "desk@example.com", "+60123999888",
                "1994-03-12", "None");
        users.addUser(walkIn);

        TestHarness.check("a patient registered at the desk can sign in afterwards",
                users.login("deskpatient", "desk1234") != null);

        List<Doctor> doctors = users.getActiveDoctors();
        TestHarness.check("there is a doctor to book with", !doctors.isEmpty());
        if (doctors.isEmpty()) return;

        // Find a doctor and a date that actually has a free rostered slot.
        Doctor chosen = null;
        String date = null;
        String slot = null;
        for (Doctor d : doctors) {
            for (int day = 1; day <= 14 && slot == null; day++) {
                String candidate = LocalDate.now().plusDays(day).toString();
                List<String> free = appointments.availableSlotsFor(d.getUserId(), candidate);
                if (!free.isEmpty()) {
                    chosen = d;
                    date = candidate;
                    slot = free.get(0);
                }
            }
            if (slot != null) break;
        }
        TestHarness.check("a free rostered slot was found", slot != null);
        if (slot == null) return;

        Appointment booked = new Appointment(appointments.nextId(), walkIn.getUserId(),
                chosen.getUserId(), date, slot, Appointment.Status.PENDING, "",
                "Booked at the front desk");
        appointments.add(booked);

        TestHarness.check("the booking is stored against the patient",
                appointments.getByPatient(walkIn.getUserId()).size() == 1);
        TestHarness.check("the slot is no longer offered to anybody else",
                !appointments.availableSlotsFor(chosen.getUserId(), date).contains(slot));
        TestHarness.check("double booking the same slot is refused",
                appointments.hasConflict(chosen.getUserId(), date, slot));

        // Confirm into a consultation room.
        List<Ward> rooms = new WardService()
                .getAvailableByType(Ward.AssetType.CONSULTATION_ROOM);
        if (!rooms.isEmpty()) {
            appointments.confirmWithRoom(booked.getAppointmentId(), rooms.get(0).getWardId());
            Appointment after = appointments.findById(booked.getAppointmentId());
            TestHarness.assertEquals("confirming sets the booking to Confirmed",
                    Appointment.Status.CONFIRMED, after.getStatus());
            TestHarness.assertEquals("confirming allocates the consultation room",
                    rooms.get(0).getWardId(), after.getRoomId());
        }

        // Reschedule.
        String newSlot = null;
        String newDate = null;
        for (int day = 1; day <= 14 && newSlot == null; day++) {
            String candidate = LocalDate.now().plusDays(day).toString();
            List<String> free = appointments.availableSlotsFor(
                    chosen.getUserId(), candidate, booked.getAppointmentId());
            for (String s : free) {
                if (!(candidate.equals(date) && s.equals(slot))) {
                    newSlot = s;
                    newDate = candidate;
                    break;
                }
            }
        }
        if (newSlot != null) {
            TestHarness.check("the booking reschedules onto another free slot",
                    appointments.reschedule(booked.getAppointmentId(), newDate, newSlot));
            Appointment moved = appointments.findById(booked.getAppointmentId());
            TestHarness.assertEquals("the new date is stored", newDate, moved.getDate());
            TestHarness.assertEquals("the new time is stored", newSlot, moved.getTime());
        }

        // Check in, wait, complete.
        appointments.updateStatus(booked.getAppointmentId(), Appointment.Status.CHECKED_IN);
        TestHarness.check("checking in marks the patient as arrived",
                appointments.findById(booked.getAppointmentId()).getStatus().hasArrived());
        appointments.updateStatus(booked.getAppointmentId(), Appointment.Status.WAITING);
        TestHarness.assertEquals("the patient moves to the waiting area",
                Appointment.Status.WAITING,
                appointments.findById(booked.getAppointmentId()).getStatus());
        appointments.updateStatus(booked.getAppointmentId(), Appointment.Status.COMPLETED);
        TestHarness.check("a completed visit is no longer changeable",
                !appointments.findById(booked.getAppointmentId()).isChangeable());

        // Cancel a second booking.
        List<String> free = appointments.availableSlotsFor(chosen.getUserId(), date);
        if (!free.isEmpty()) {
            Appointment second = new Appointment(appointments.nextId(), walkIn.getUserId(),
                    chosen.getUserId(), date, free.get(0), Appointment.Status.PENDING, "", "");
            appointments.add(second);
            appointments.updateStatus(second.getAppointmentId(), Appointment.Status.CANCELLED);
            TestHarness.assertEquals("cancelling releases the booking",
                    Appointment.Status.CANCELLED,
                    appointments.findById(second.getAppointmentId()).getStatus());
            TestHarness.check("the cancelled slot is offered again",
                    appointments.availableSlotsFor(chosen.getUserId(), date)
                            .contains(second.getTime()));
        }
    }

    // ------------------------------------------------------------------

    private static void pharmacyWorkflow() {
        TestHarness.suite("Pharmacy: queue, prepare, dispense");

        PrescriptionService prescriptions = new PrescriptionService();
        List<Prescription> pending = prescriptions.getByDispenseStatus(
                Prescription.DispenseStatus.PENDING);
        TestHarness.check("the dispensing queue is populated from real prescriptions",
                !pending.isEmpty());
        if (pending.isEmpty()) return;

        Prescription p = pending.get(0);
        String before = p.getMedication() + "|" + p.getDosage() + "|" + p.getFrequency()
                + "|" + p.getDurationDays();

        TestHarness.check("the item moves to Processing",
                prescriptions.setDispenseStatus(p.getPrescriptionId(),
                        Prescription.DispenseStatus.PROCESSING));
        TestHarness.assertEquals("Processing is stored",
                Prescription.DispenseStatus.PROCESSING,
                prescriptions.findById(p.getPrescriptionId()).getDispenseStatus());

        TestHarness.check("the item dispenses",
                prescriptions.dispense(p.getPrescriptionId(), "U045",
                        LocalDate.now().toString(), "Counselled on food interaction"));

        Prescription after = prescriptions.findById(p.getPrescriptionId());
        TestHarness.check("the item is recorded as dispensed", after.isDispensed());
        TestHarness.assertEquals("the dispensing account is recorded", "U045",
                after.getDispensedBy());
        TestHarness.assertEquals("the dispensing date is recorded",
                LocalDate.now().toString(), after.getDispensedDate());
        TestHarness.assertEquals("the dispensary note is recorded",
                "Counselled on food interaction", after.getPharmacyNotes());

        String afterFields = after.getMedication() + "|" + after.getDosage() + "|"
                + after.getFrequency() + "|" + after.getDurationDays();
        TestHarness.assertEquals("the prescriber's clinical fields are untouched",
                before, afterFields);

        TestHarness.check("a dispensed item drops out of the outstanding queue",
                !prescriptions.getByDispenseStatus(Prescription.DispenseStatus.PENDING)
                        .contains(after));
    }

    // ------------------------------------------------------------------

    private static void laboratoryWorkflow() {
        TestHarness.suite("Laboratory: schedule a bench, issue a result");
        diagnosticWorkflow(LabRequest.RequestType.LAB_TEST, Ward.AssetType.LAB,
                "Haemoglobin 13.8 g/dL. White cell count within reference range.");
    }

    private static void radiologyWorkflow() {
        TestHarness.suite("Radiology: book a room, issue a report");
        diagnosticWorkflow(LabRequest.RequestType.XRAY, Ward.AssetType.IMAGING_ROOM,
                "No acute bony injury. Soft tissues unremarkable.");
    }

    private static void diagnosticWorkflow(LabRequest.RequestType type,
                                           Ward.AssetType roomType, String finding) {
        LabRequestService requests = new LabRequestService();
        WardService wards = new WardService();

        LabRequest target = null;
        for (LabRequest r : requests.getAll()) {
            if (r.getType() == type && r.getStatus() == LabRequest.Status.PENDING) {
                target = r;
                break;
            }
        }
        TestHarness.check("a pending " + type.getLabel() + " request is waiting", target != null);
        if (target == null) return;

        List<Ward> rooms = wards.getAvailableByType(roomType);
        TestHarness.check("a " + roomType.getLabel() + " is available", !rooms.isEmpty());
        if (rooms.isEmpty()) return;

        TestHarness.check("the request books into the room",
                requests.scheduleIntoRoom(target.getRequestId(), rooms.get(0).getWardId()));
        LabRequest scheduled = requests.findById(target.getRequestId());
        TestHarness.assertEquals("the request is now Scheduled",
                LabRequest.Status.SCHEDULED, scheduled.getStatus());
        TestHarness.assertEquals("the allocated room is stored",
                rooms.get(0).getWardId(), scheduled.getRoomId());

        TestHarness.check("the result is accepted",
                requests.completeWithResult(target.getRequestId(), finding));

        LabRequest done = requests.findById(target.getRequestId());
        TestHarness.assertEquals("the request is now Completed",
                LabRequest.Status.COMPLETED, done.getStatus());
        TestHarness.check("the finding is stored on the request", done.hasResult());
        TestHarness.assertEquals("the finding is stored verbatim", finding, done.getResultNotes());
        TestHarness.check("the completion date is recorded",
                !done.getCompletedDate().isEmpty());

        // The write-back that closes the diagnostic loop.
        if (!done.getAssessmentId().isEmpty()) {
            com.hms.model.Assessment a =
                    new com.hms.service.AssessmentService().findById(done.getAssessmentId());
            TestHarness.check("the result is written onto the patient's assessment record",
                    a != null && a.toFileString().contains(finding.substring(0, 12)));
        }
    }

    // ------------------------------------------------------------------

    private static void billingWorkflow() {
        TestHarness.suite("Billing and accounting: collect, then reconcile");

        BillingService billing = new BillingService();
        List<Billing> all = billing.getAll();
        TestHarness.check("there are invoices on file", !all.isEmpty());
        if (all.isEmpty()) return;

        Billing unpaid = null;
        for (Billing b : all) {
            if (!b.isSettled()) {
                unpaid = b;
                break;
            }
        }
        TestHarness.check("an unsettled invoice exists to collect", unpaid != null);
        if (unpaid == null) return;

        double outstandingBefore = billing.outstandingFor(unpaid.getPatientId());
        double amount = unpaid.getFinalAmount();

        TestHarness.check("the billing counter records the payment",
                billing.markPaid(unpaid.getBillId()));

        Billing after = billing.findById(unpaid.getBillId());
        TestHarness.check("the invoice is settled", after.isSettled());
        TestHarness.check("the settlement date is recorded", !after.getPaidDate().isEmpty());
        TestHarness.assertEqualsDouble("the amount is unchanged by settlement",
                amount, after.getFinalAmount());
        TestHarness.assertEqualsDouble("the patient's outstanding balance falls by the amount",
                outstandingBefore - amount, billing.outstandingFor(unpaid.getPatientId()));

        // The accounting view is derived from the same ledger.
        List<Billing> ledger = billing.getAll();
        double billed = billing.totalOf(ledger, false);
        double collected = billing.totalOf(ledger, true);
        TestHarness.check("collected never exceeds billed", collected <= billed + 0.005);
        TestHarness.check("the revenue summary reconciles to the ledger",
                Math.abs((billed - collected) - outstandingAcrossLedger(ledger)) < 0.01);
    }

    private static double outstandingAcrossLedger(List<Billing> ledger) {
        double n = 0;
        for (Billing b : ledger) {
            if (!b.isSettled()) n += b.getFinalAmount();
        }
        return n;
    }

    // ------------------------------------------------------------------

    private static void housekeepingWorkflow() {
        TestHarness.suite("Housekeeping: the job closes and the bed comes back");

        BedService beds = new BedService();
        CleaningTaskService tasks = new CleaningTaskService();

        // Put one bed into the state housekeeping exists to clear.
        List<Bed> available = beds.getByStatus(Bed.Status.AVAILABLE);
        TestHarness.check("there is a bed to work with", !available.isEmpty());
        if (available.isEmpty()) return;

        Bed bed = available.get(0);
        bed.setStatus(Bed.Status.CLEANING);
        beds.update(bed);
        TestHarness.assertEquals("the bed is awaiting cleaning", Bed.Status.CLEANING,
                beds.findById(bed.getBedId()).getStatus());

        CleaningTask job = new CleaningTask(tasks.nextId(), bed.getWardId(), bed.getBedId(),
                "Terminal clean and re-make bed " + bed.getLabel(),
                CleaningTask.Status.PENDING, "", LocalDate.now().toString(), "", "");
        tasks.add(job);

        TestHarness.check("the job appears on the open worklist",
                tasks.getOpen().stream()
                        .anyMatch(t -> t.getTaskId().equals(job.getTaskId())));
        TestHarness.check("a housekeeper takes the job",
                tasks.start(job.getTaskId(), "U051"));
        TestHarness.assertEquals("the job is In Progress", CleaningTask.Status.IN_PROGRESS,
                tasks.findById(job.getTaskId()).getStatus());
        TestHarness.assertEquals("the job is assigned to the housekeeper", "U051",
                tasks.findById(job.getTaskId()).getAssignedTo());

        TestHarness.check("the job closes",
                tasks.complete(job.getTaskId(), "U051", "Terminal clean completed"));

        CleaningTask closed = tasks.findById(job.getTaskId());
        TestHarness.check("the job is Completed", closed.isClosed());
        TestHarness.check("the closing date is recorded", !closed.getCompletedDate().isEmpty());
        TestHarness.assertEquals("the closing note is recorded",
                "Terminal clean completed", closed.getNotes());

        // The point of the whole exercise.
        TestHarness.assertEquals("closing the job released the bed on the ward board",
                Bed.Status.AVAILABLE, beds.findById(bed.getBedId()).getStatus());
        TestHarness.check("a closed job cannot be closed again",
                !tasks.complete(job.getTaskId(), "U051", "again"));
    }

    // ------------------------------------------------------------------

    private static void maintenanceWorkflow() {
        TestHarness.suite("Maintenance: out of service, and back");

        WardService wards = new WardService();
        List<Ward> consultation = wards.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM);
        TestHarness.check("a consultation room is available to work on",
                !consultation.isEmpty());
        if (consultation.isEmpty()) return;

        Ward room = consultation.get(0);
        int availableBefore = wards.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM).size();

        room.setAvailable(false);
        wards.update(room);

        TestHarness.check("the asset is out of service",
                !wards.findById(room.getWardId()).isAvailable());
        TestHarness.assertEquals("it leaves the allocatable pool", availableBefore - 1,
                wards.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM).size());
        TestHarness.check("it can no longer be allocated automatically",
                !room.getWardId().equals(wards.allocateFirstAvailable(
                        Ward.AssetType.CONSULTATION_ROOM) == null ? ""
                        : wards.allocateFirstAvailable(
                                Ward.AssetType.CONSULTATION_ROOM).getWardId()));

        room.setAvailable(true);
        wards.update(room);
        TestHarness.check("the asset returns to service",
                wards.findById(room.getWardId()).isAvailable());
        TestHarness.assertEquals("it rejoins the allocatable pool", availableBefore,
                wards.getAvailableByType(Ward.AssetType.CONSULTATION_ROOM).size());

        // Maintenance changes availability only; the asset itself is unchanged.
        Ward reloaded = wards.findById(room.getWardId());
        TestHarness.assertEquals("the asset name is unchanged", room.getName(),
                reloaded.getName());
        TestHarness.assertEquals("the asset category is unchanged", room.getType(),
                reloaded.getType());
        TestHarness.assertEquals("the asset capacity is unchanged", room.getCapacity(),
                reloaded.getCapacity());
    }
}
