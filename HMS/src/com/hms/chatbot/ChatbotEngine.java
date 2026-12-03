package com.hms.chatbot;

import com.hms.i18n.Messages;
import com.hms.model.Appointment;
import com.hms.model.Billing;
import com.hms.model.Department;
import com.hms.model.Doctor;
import com.hms.model.LabRequest;
import com.hms.model.Patient;
import com.hms.model.Prescription;
import com.hms.model.User;
import com.hms.service.AppointmentService;
import com.hms.service.BillingService;
import com.hms.service.DepartmentService;
import com.hms.service.LabRequestService;
import com.hms.service.PrescriptionService;
import com.hms.service.UserService;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ChatbotEngine {

    private static final class Rule {
        final String intent;
        final List<String> keywords;

        Rule(String intent, String... keywords) {
            this.intent = intent;
            this.keywords = Arrays.asList(keywords);
        }
    }

    private static final List<String> MEDICAL_WORDS = Arrays.asList(
            "diagnose",
            "diagnosis",
            "diagnose me",
            "what is wrong with me",
            "do i have",
            "symptom",
            "symptoms",
            "treat me",
            "cure me",
            "medicine for",
            "what medicine",
            "which medicine",
            "should i take",
            "is it serious",
            "why do i feel",
            "what disease",
            "am i sick",
            "تشخيص",
            "شخصني",
            "ما هو مرضي",
            "ايش فيني",
            "وش فيني",
            "اعراض",
            "أعراض",
            "كيف اعالج",
            "كيف أعالج",
            "ما الدواء",
            "اي دواء",
            "أي دواء",
            "هل انا مريض",
            "诊断",
            "我得了",
            "症状",
            "怎么治",
            "吃什么药",
            "严重吗",
            "diagnosis saya",
            "gejala",
            "ubat apa",
            "adakah saya sakit",
            "rawat saya",
            "teruk tak"
    );

    private static final List<Rule> RULES = Arrays.asList(

            new Rule("MY_APPOINTMENTS",
                    "my appointment",
                    "my appointments",
                    "appointment today",
                    "appointments today",
                    "do i have an appointment",
                    "do i have any appointment",
                    "when is my appointment",
                    "when is my next appointment",
                    "next appointment",
                    "my next appointment",
                    "appointment tomorrow",
                    "appointment this week",
                    "我的预约",
                    "我有预约",
                    "今天的预约",
                    "什么时候看病",
                    "下一个预约",
                    "temujanji saya",
                    "bila temujanji",
                    "temujanji saya bila",
                    "janji saya",
                    "مواعيدي",
                    "موعدي",
                    "موعدي اليوم",
                    "موعدي القادم",
                    "متى موعدي",
                    "عندي موعد"
            ),

            new Rule("BOOK",
                    "book",
                    "booking",
                    "make an appointment",
                    "make appointment",
                    "new appointment",
                    "schedule an appointment",
                    "schedule appointment",
                    "i want an appointment",
                    "i need an appointment",
                    "how can i book",
                    "how do i book",
                    "预约",
                    "挂号",
                    "怎么预约",
                    "tempah",
                    "menempah",
                    "buat temujanji",
                    "book appointment",
                    "احجز",
                    "حجز موعد",
                    "ابغى احجز",
                    "أبغى احجز",
                    "اريد حجز",
                    "أريد حجز"
            ),

            new Rule("VIEW_APPOINTMENTS",
                    "see my appointments",
                    "view appointments",
                    "where are my appointments",
                    "appointment list",
                    "show my appointments",
                    "list my appointments",
                    "查看预约",
                    "预约在哪",
                    "lihat temujanji",
                    "senarai temujanji",
                    "عرض مواعيدي",
                    "قائمة المواعيد"
            ),

            new Rule("LAB_RESULTS",
                    "lab result",
                    "lab results",
                    "test result",
                    "test results",
                    "blood test",
                    "blood tests",
                    "my test",
                    "my tests",
                    "my lab",
                    "my labs",
                    "imaging",
                    "x-ray",
                    "xray",
                    "scan result",
                    "scan results",
                    "radiology",
                    "where are my results",
                    "where are my lab results",
                    "show my results",
                    "化验",
                    "检验结果",
                    "报告",
                    "影像",
                    "x光",
                    "拍片",
                    "keputusan makmal",
                    "ujian darah",
                    "pengimejan",
                    "x-ray saya",
                    "نتائج التحاليل",
                    "نتيجة التحليل",
                    "نتائج الفحص",
                    "تحاليل",
                    "فحوصاتي"
            ),

            new Rule("PRESCRIPTION",
                    "prescription",
                    "prescriptions",
                    "medication",
                    "medications",
                    "my medicine",
                    "my medicines",
                    "my medication",
                    "drugs",
                    "pills",
                    "my prescription",
                    "show my prescription",
                    "处方",
                    "药",
                    "开药",
                    "用药",
                    "preskripsi",
                    "ubat saya",
                    "senarai ubat",
                    "الوصفة",
                    "وصفتي",
                    "أدويتي",
                    "ادويتي",
                    "أدويتي",
                    "دوائي"
            ),

            new Rule("BILLING",
                    "bill",
                    "bills",
                    "billing",
                    "pay",
                    "payment",
                    "invoice",
                    "invoices",
                    "how much do i owe",
                    "how much is my bill",
                    "outstanding",
                    "unpaid",
                    "my bill",
                    "my bills",
                    "账单",
                    "缴费",
                    "付款",
                    "多少钱",
                    "欠费",
                    "bil",
                    "bayar",
                    "pembayaran",
                    "invois",
                    "berapa",
                    "فاتورة",
                    "فواتيري",
                    "الفاتورة",
                    "كم علي",
                    "المبلغ المستحق"
            ),

            new Rule("CHECKIN",
                    "check in",
                    "check-in",
                    "checkin",
                    "qr",
                    "qr code",
                    "arrive",
                    "arrived",
                    "签到",
                    "报到",
                    "二维码",
                    "daftar masuk",
                    "kod qr",
                    "تسجيل الدخول",
                    "تسجيل الوصول",
                    "كود qr"
            ),

            new Rule("DEPARTMENTS",
                    "department",
                    "departments",
                    "specialty",
                    "specialties",
                    "which clinics",
                    "clinic",
                    "clinics",
                    "what departments",
                    "what specialties",
                    "科室",
                    "部门",
                    "专科",
                    "jabatan",
                    "kepakaran",
                    "klinik apa",
                    "الأقسام",
                    "قسم",
                    "العيادات",
                    "التخصصات"
            ),

            new Rule("HISTORY",
                    "medical history",
                    "my history",
                    "my records",
                    "past visits",
                    "previous visit",
                    "previous visits",
                    "medical records",
                    "病历",
                    "就诊记录",
                    "历史",
                    "sejarah perubatan",
                    "rekod saya",
                    "lawatan lepas",
                    "السجل الطبي",
                    "تاريخي الطبي",
                    "سجلي الطبي",
                    "زياراتي السابقة"
            ),

            new Rule("SERVICES",
                    "services",
                    "what do you offer",
                    "facilities",
                    "what services",
                    "available services",
                    "what can i do",
                    "what can i do here",
                    "服务",
                    "提供什么",
                    "设施",
                    "perkhidmatan",
                    "kemudahan",
                    "apa yang ditawarkan",
                    "الخدمات",
                    "ايش الخدمات",
                    "ما هي الخدمات"
            ),

            new Rule("EMERGENCY",
                    "emergency",
                    "emergencies",
                    "urgent",
                    "999",
                    "ambulance",
                    "accident",
                    "急诊",
                    "紧急",
                    "救护车",
                    "事故",
                    "kecemasan",
                    "ambulans",
                    "segera",
                    "طوارئ",
                    "الطوارئ",
                    "اسعاف",
                    "إسعاف",
                    "حادث"
            ),

            new Rule("WAITING",
                    "waiting list",
                    "fully booked",
                    "no slots",
                    "queue",
                    "wait list",
                    "候补",
                    "排队",
                    "约满",
                    "senarai menunggu",
                    "penuh",
                    "giliran",
                    "قائمة الانتظار",
                    "انتظار",
                    "مافي مواعيد",
                    "لا توجد مواعيد"
            ),

            new Rule("CANCEL",
                    "cancel",
                    "reschedule",
                    "change my appointment",
                    "postpone",
                    "cancel appointment",
                    "取消",
                    "改期",
                    "更改预约",
                    "batal",
                    "tukar temujanji",
                    "tunda",
                    "إلغاء",
                    "الغاء",
                    "تغيير الموعد",
                    "تأجيل الموعد"
            ),

            new Rule("PROFILE",
                    "profile",
                    "my details",
                    "my information",
                    "change my phone",
                    "update my phone",
                    "update my email",
                    "personal information",
                    "资料",
                    "个人信息",
                    "改电话",
                    "profil",
                    "butiran saya",
                    "tukar telefon",
                    "ملفي",
                    "بياناتي",
                    "معلوماتي",
                    "تغيير رقم الهاتف"
            ),

            new Rule("LANGUAGE",
                    "language",
                    "chinese",
                    "malay",
                    "english",
                    "arabic",
                    "translate",
                    "change language",
                    "语言",
                    "中文",
                    "英文",
                    "马来文",
                    "bahasa",
                    "terjemah",
                    "tukar bahasa",
                    "اللغة",
                    "عربي",
                    "العربية",
                    "تغيير اللغة"
            ),

            new Rule("HOURS",
                    "opening hours",
                    "opening time",
                    "what time",
                    "when do you open",
                    "when are you open",
                    "closing",
                    "closing time",
                    "营业时间",
                    "几点",
                    "开门",
                    "waktu operasi",
                    "pukul berapa",
                    "waktu buka",
                    "ساعات العمل",
                    "متى تفتحون",
                    "متى يفتح",
                    "متى تقفلون"
            ),

            new Rule("GREETING",
                    "hello",
                    "hi",
                    "hey",
                    "good morning",
                    "good afternoon",
                    "good evening",
                    "how are you",
                    "你好",
                    "您好",
                    "早上好",
                    "helo",
                    "hai",
                    "selamat pagi",
                    "apa khabar",
                    "مرحبا",
                    "مرحباً",
                    "السلام عليكم",
                    "هلا",
                    "اهلا",
                    "أهلا",
                    "كيف حالك"
            ),

            new Rule("HELP",
                    "help",
                    "what can you do",
                    "what can you help with",
                    "how can you help",
                    "what do you know",
                    "what can i ask",
                    "help me",
                    "帮助",
                    "你能做什么",
                    "bantuan",
                    "apa yang boleh anda bantu",
                    "مساعدة",
                    "ماذا تستطيع",
                    "كيف تساعدني",
                    "ايش تقدر تسوي",
                    "وش تقدر تسوي"
            )
    );

    private final User user;
    private final AppointmentService appointmentService = new AppointmentService();
    private final PrescriptionService prescriptionService = new PrescriptionService();
    private final BillingService billingService = new BillingService();
    private final LabRequestService labRequestService = new LabRequestService();
    private final DepartmentService departmentService = new DepartmentService();
    private final UserService userService = new UserService();

    public ChatbotEngine(User user) {
        this.user = user;
    }

    public String greeting() {
        String name = user == null ? "" : firstWord(user.getFullName());

        if (user instanceof Doctor) {
            return Messages.t("chat.greeting", name);
        }

        if (user instanceof Patient) {
            return Messages.t("chat.greeting", name);
        }

        return Messages.t("chat.greeting", name);
    }

    public List<String> suggestions() {
        List<String> out = new ArrayList<>();

        if (user instanceof Patient) {
            out.add(Messages.t("chat.s.myAppointments"));
            out.add(Messages.t("chat.s.labResults"));
            out.add(Messages.t("chat.s.billing"));
            out.add(Messages.t("chat.s.book"));
        } else if (user instanceof Doctor) {
            out.add(Messages.t("chat.s.todayAppointments"));
            out.add(Messages.t("chat.s.labResults"));
            out.add(Messages.t("chat.s.departments"));
        } else {
            out.add(Messages.t("chat.s.departments"));
            out.add(Messages.t("chat.s.services"));
            out.add(Messages.t("chat.s.hours"));
        }

        return out;
    }

    public String answer(String question) {

        if (question == null || question.trim().isEmpty()) {
            return Messages.t("chat.unknown");
        }

        String q = normalize(question);

        if (q.isEmpty()) {
            return Messages.t("chat.unknown");
        }

        if (isMedicalQuestion(q)) {
            return Messages.t("chat.medical");
        }

        if (isSmallTalk(q)) {
            return smallTalk(q);
        }

        String intent = bestIntent(q);

        if (intent == null) {
            return smartFallback(q);
        }

        switch (intent) {

            case "MY_APPOINTMENTS":
                return myAppointments();

            case "BOOK":
                return Messages.t("chat.a.book");

            case "VIEW_APPOINTMENTS":
                return viewAppointments();

            case "LAB_RESULTS":
                return labResults();

            case "PRESCRIPTION":
                return prescriptions();

            case "BILLING":
                return billing();

            case "CHECKIN":
                return Messages.t("chat.a.checkin");

            case "DEPARTMENTS":
                return departments();

            case "HISTORY":
                return history();

            case "SERVICES":
                return Messages.t("chat.a.services");

            case "EMERGENCY":
                return Messages.t("chat.a.emergency");

            case "WAITING":
                return Messages.t("chat.a.waiting");

            case "CANCEL":
                return Messages.t("chat.a.cancel");

            case "PROFILE":
                return profile();

            case "LANGUAGE":
                return Messages.t("chat.a.language");

            case "HOURS":
                return Messages.t("chat.a.hours");

            case "GREETING":
                return greeting();

            case "HELP":
                return help();

            default:
                return smartFallback(q);
        }
    }

    private String bestIntent(String q) {

        String best = null;
        int bestScore = 0;

        Set<String> questionWords = new HashSet<>(Arrays.asList(q.split("\\s+")));

        for (Rule rule : RULES) {

            int score = 0;

            for (String keyword : rule.keywords) {

                String k = normalize(keyword);

                if (k.isEmpty()) {
                    continue;
                }

                if (q.contains(k)) {
                    score += k.length() * 3;
                }

                String[] parts = k.split("\\s+");

                for (String part : parts) {
                    if (part.length() >= 3 && questionWords.contains(part)) {
                        score += part.length();
                    }
                }
            }

            if (score > bestScore) {
                bestScore = score;
                best = rule.intent;
            }
        }

        return bestScore >= 3 ? best : null;
    }

    private boolean isMedicalQuestion(String q) {

        for (String word : MEDICAL_WORDS) {
            String w = normalize(word);

            if (q.contains(w)) {
                return true;
            }
        }

        return false;
    }

    private boolean isSmallTalk(String q) {

        return q.equals("hi")
                || q.equals("hello")
                || q.equals("hey")
                || q.equals("helo")
                || q.equals("hai")
                || q.equals("مرحبا")
                || q.equals("مرحباً")
                || q.equals("هلا")
                || q.equals("اهلا")
                || q.equals("أهلا")
                || q.equals("你好")
                || q.equals("您好")
                || q.equals("how are you")
                || q.equals("كيف حالك")
                || q.equals("apa khabar");
    }

    private String smallTalk(String q) {

        if (q.contains("how are you")
                || q.contains("كيف حالك")
                || q.contains("apa khabar")) {

            return "I am here to help you with the hospital system. "
                    + "You can ask about appointments, lab results, prescriptions, billing, departments, services and more.";
        }

        return greeting();
    }

    private String smartFallback(String q) {

        if (containsAny(q,
                "appointment",
                "appointments",
                "موعد",
                "مواعيد",
                "temujanji",
                "预约")) {
            return myAppointments();
        }

        if (containsAny(q,
                "lab",
                "labs",
                "result",
                "results",
                "test",
                "تحاليل",
                "فحص",
                "化验",
                "检验")) {
            return labResults();
        }

        if (containsAny(q,
                "bill",
                "billing",
                "payment",
                "invoice",
                "فاتورة",
                "فواتير")) {
            return billing();
        }

        if (containsAny(q,
                "medicine",
                "medication",
                "prescription",
                "دواء",
                "دوائي",
                "وصفة",
                "处方")) {
            return prescriptions();
        }

        if (containsAny(q,
                "department",
                "departments",
                "clinic",
                "specialty",
                "قسم",
                "أقسام",
                "عيادة",
                "专科")) {
            return departments();
        }

        if (containsAny(q,
                "help",
                "مساعدة",
                "ساعدني",
                "帮助")) {
            return help();
        }

        return Messages.t("chat.unknown");
    }

    private boolean containsAny(String text, String... words) {

        for (String word : words) {
            if (text.contains(normalize(word))) {
                return true;
            }
        }

        return false;
    }

    private String myAppointments() {

        if (user == null) {
            return Messages.t("chat.unknown");
        }

        if (user instanceof Doctor) {

            String today = LocalDate.now().toString();

            List<Appointment> list =
                    appointmentService.getByDoctorAndDate(
                            user.getUserId(),
                            today
                    );

            if (list.isEmpty()) {
                return Messages.t("chat.a.doctorToday.none");
            }

            StringBuilder sb =
                    new StringBuilder(
                            Messages.t("chat.a.doctorToday", list.size())
                    );

            for (Appointment a : list) {

                sb.append('\n')
                        .append("• ")
                        .append(a.getTime())
                        .append(" ")
                        .append(nameOf(a.getPatientId()))
                        .append(" (")
                        .append(a.getStatus().getLabel())
                        .append(')');
            }

            return sb.toString();
        }

        if (user instanceof Patient) {

            List<Appointment> upcoming = new ArrayList<>();

            String today = LocalDate.now().toString();

            for (Appointment a :
                    appointmentService.getByPatient(user.getUserId())) {

                if (a.getStatus().isActive()
                        && a.getDate().compareTo(today) >= 0) {

                    upcoming.add(a);
                }
            }

            if (upcoming.isEmpty()) {
                return Messages.t("chat.a.myAppointments.none");
            }

            StringBuilder sb =
                    new StringBuilder(
                            Messages.t(
                                    "chat.a.myAppointments",
                                    upcoming.size()
                            )
                    );

            for (Appointment a : upcoming) {

                sb.append('\n')
                        .append("• ")
                        .append(a.getDate())
                        .append(" ")
                        .append(a.getTime())
                        .append(" ")
                        .append(nameOf(a.getDoctorId()))
                        .append(" (")
                        .append(a.getStatus().getLabel())
                        .append(')');
            }

            return sb.toString();
        }

        return Messages.t("chat.a.viewAppointments");
    }

    private String viewAppointments() {

        if (user instanceof Patient || user instanceof Doctor) {
            return myAppointments();
        }

        return Messages.t("chat.a.viewAppointments");
    }

    private String labResults() {

        if (!(user instanceof Patient)) {
            return Messages.t("chat.a.labResults");
        }

        int done = 0;

        for (LabRequest r :
                labRequestService.getByPatient(user.getUserId())) {

            if (r.getStatus() == LabRequest.Status.COMPLETED) {
                done++;
            }
        }

        if (done == 0) {
            return Messages.t("chat.a.myResults.none")
                    + "\n"
                    + Messages.t("chat.a.labResults");
        }

        return Messages.t("chat.a.myResults", done)
                + "\n"
                + Messages.t("chat.a.labResults");
    }

    private String prescriptions() {

        if (!(user instanceof Patient)) {
            return Messages.t("chat.a.prescription");
        }

        List<Prescription> list =
                prescriptionService.getByPatient(user.getUserId());

        if (list.isEmpty()) {
            return Messages.t("chat.a.myPrescriptions.none");
        }

        Prescription latest =
                list.get(list.size() - 1);

        String desc =
                latest.getMedication()
                        + " "
                        + latest.getDosage();

        return Messages.t(
                        "chat.a.myPrescriptions",
                        list.size(),
                        desc.trim()
                )
                + "\n"
                + Messages.t("chat.a.prescription");
    }

    private String billing() {

        if (!(user instanceof Patient)) {
            return Messages.t("chat.a.billing");
        }

        int unpaid = 0;
        double total = 0;

        for (Billing b :
                billingService.getByPatient(user.getUserId())) {

            if (b.getStatus() != Billing.Status.PAID) {

                unpaid++;
                total += b.getFinalAmount();
            }
        }

        if (unpaid == 0) {
            return Messages.t("chat.a.myBills.none")
                    + "\n"
                    + Messages.t("chat.a.billing");
        }

        return Messages.t(
                        "chat.a.myBills",
                        unpaid,
                        String.format(
                                Locale.ROOT,
                                "%.2f",
                                total
                        )
                )
                + "\n"
                + Messages.t("chat.a.billing");
    }

    private String departments() {

        List<Department> all =
                departmentService.getAll();

        if (all.isEmpty()) {
            return Messages.t("common.none.found");
        }

        StringBuilder names =
                new StringBuilder();

        for (int i = 0; i < all.size(); i++) {

            if (i > 0) {
                names.append(", ");
            }

            names.append(all.get(i).getName());
        }

        return Messages.t(
                "chat.a.departments",
                names.toString()
        );
    }

    private String history() {

        if (user instanceof Patient) {
            return Messages.t("chat.a.history");
        }

        return Messages.t("chat.a.history");
    }

    private String profile() {

        return Messages.t("chat.a.profile");
    }

    private String help() {

        if (user instanceof Patient) {

            return "I can help you with your hospital account, "
                    + "appointments, lab results, prescriptions, billing, "
                    + "check-in, departments, services and your profile.";
        }

        if (user instanceof Doctor) {

            return "I can help you with the hospital system, "
                    + "today's appointments, patients, lab information, "
                    + "departments, services and other system functions.";
        }

        return "I can help you with hospital departments, services, "
                + "opening hours, appointments and general system information.";
    }

    private String nameOf(String userId) {

        User u = userService.findById(userId);

        return u == null
                ? userId
                : u.getFullName();
    }

    private static String firstWord(String s) {

        if (s == null || s.trim().isEmpty()) {
            return "";
        }

        String[] parts =
                s.trim().split("\\s+");

        return parts[parts.length - 1];
    }

    private static String normalize(String text) {

        if (text == null) {
            return "";
        }

        String s =
                text.toLowerCase(Locale.ROOT).trim();

        s = s.replace('أ', 'ا');
        s = s.replace('إ', 'ا');
        s = s.replace('آ', 'ا');
        s = s.replace('ة', 'ه');
        s = s.replace('ى', 'ي');
        s = s.replace('ؤ', 'و');
        s = s.replace('ئ', 'ي');

        s = s.replace("؟", " ");
        s = s.replace("?", " ");
        s = s.replace("!", " ");
        s = s.replace(",", " ");
        s = s.replace(".", " ");
        s = s.replace("،", " ");
        s = s.replace(":", " ");
        s = s.replace(";", " ");
        s = s.replace("-", " ");

        s = s.replaceAll("\\s+", " ");

        return s.trim();
    }
}