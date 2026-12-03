package com.hms.report;

import com.hms.model.Appointment;
import com.hms.model.LabRequest;
import com.hms.model.RosterEntry;
import com.hms.model.Ward;
import com.hms.service.AppointmentService;
import com.hms.service.LabRequestService;
import com.hms.service.RosterService;
import com.hms.service.UserService;
import com.hms.service.WardService;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** INHERITANCE: how the hospital's physical assets and staff rosters are being used. */
public class AssetUtilisationReport extends Report {

    private final WardService wardService = new WardService();
    private final AppointmentService appointmentService = new AppointmentService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final RosterService rosterService = new RosterService();
    private final UserService userService = new UserService();

    @Override
    public String getTitle() { return "Asset & Roster Utilisation"; }

    @Override
    public String getDescription() {
        return "Consultation rooms, wards, labs and imaging rooms, plus weekly shift coverage.";
    }

    @Override
    protected void buildBody(StringBuilder sb) {
        List<Ward> assets = wardService.getAll();

        section(sb, "PHYSICAL ASSET INVENTORY");
        if (assets.isEmpty()) {
            sb.append("  No physical assets have been registered by Admin Staff yet.\n");
        } else {
            for (Ward.AssetType type : Ward.AssetType.values()) {
                List<Ward> ofType = wardService.getByType(type);
                long available = ofType.stream().filter(Ward::isAvailable).count();
                int beds = ofType.stream().mapToInt(Ward::getCapacity).sum();
                sb.append(String.format("  %-24s %2d total, %2d available, capacity %d%n",
                        type.getLabel(), ofType.size(), available, beds));
            }
        }

        section(sb, "ROOM ALLOCATION IN USE");
        Map<String, Integer> roomUse = new LinkedHashMap<>();
        for (Appointment a : appointmentService.getAll()) {
            if (!a.getRoomId().isEmpty() && a.getStatus().isActive()) {
                roomUse.merge(wardService.nameOf(a.getRoomId()), 1, Integer::sum);
            }
        }
        for (LabRequest r : labRequestService.getAll()) {
            if (!r.getRoomId().isEmpty()) {
                roomUse.merge(wardService.nameOf(r.getRoomId()), 1, Integer::sum);
            }
        }
        if (roomUse.isEmpty()) {
            sb.append("  No rooms are currently allocated to a booking or a diagnostic request.\n");
        } else {
            for (Map.Entry<String, Integer> e : roomUse.entrySet()) {
                row(sb, e.getKey(), e.getValue() + " allocation(s)");
            }
        }

        section(sb, "WEEKLY SHIFT COVERAGE");
        List<RosterEntry> roster = rosterService.getAll();
        if (roster.isEmpty()) {
            sb.append("  No shifts have been rostered. Patients cannot book any slots until\n");
            sb.append("  a Medical Manager assigns doctors to shifts.\n");
        } else {
            Map<String, Integer> perDay = new LinkedHashMap<>();
            for (String day : RosterService.DAYS) perDay.put(day, 0);
            for (RosterEntry r : roster) perDay.merge(r.getDayOfWeek(), 1, Integer::sum);
            int max = perDay.values().stream().mapToInt(Integer::intValue).max().orElse(0);
            for (Map.Entry<String, Integer> e : perDay.entrySet()) {
                sb.append(String.format("  %-12s %3d doctor(s)  %s%n",
                        e.getKey(), e.getValue(), bar(e.getValue(), max)));
            }
            long rostered = userService.getActiveDoctors().stream()
                    .filter(d -> rosterService.hasAnyShift(d.getUserId())).count();
            row(sb, "Doctors with at least one shift",
                    rostered + " of " + userService.getActiveDoctors().size());
        }
    }
}
