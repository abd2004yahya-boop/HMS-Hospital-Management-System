# Hospital Management System (HMS)

A desktop Hospital Management System written in **Java (Swing)**. It supports the day-to-day work of a hospital — appointments, patient records, clinical workflows, wards and beds, billing, reporting and staff administration — with **role-based access control (RBAC)** so every user only sees the screens that belong to their role.

All data is stored in plain-text files, so the system runs without a database server.

---

## Screenshots

| Login | Administration Dashboard |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Administration dashboard](docs/screenshots/admin-dashboard.png) |

![Hospital overview](docs/screenshots/hospital-overview.png)

## Demo accounts

The project ships with demonstration data only. Use these accounts to explore each role:

| Role | Username | Password |
|---|---|---|
| System Administrator | `admin` | `admin123` |
| Medical Manager | `yaya` | `yaya123` |
| Doctor | `ahmed` | `ahmed123` |

## Features


### Role-based access control
- Five account types: **System Administrator / Administrative Staff**, **Medical Manager**, **Doctor**, **Nurse** and **Patient**.
- Each role has its own dashboard and menu. Authorisation is decided in one place (`AccessControl`) and checked again when a screen is created, so a screen a role does not own can never be opened.
- Denied access attempts are written to the **audit trail**.
- Least privilege: nothing is granted implicitly, and administrative staff are limited by their staff profile (for example reception or housekeeping).

### Patients and appointments
- Patient self-registration and profile management.
- Book, view and manage appointments; reception check-in; waiting list.
- Medical history, discharge summaries and a patient journey view.
- Billing view, insurance networks and feedback.

### Clinical workflow
- Doctor dashboard, assigned patients, appointments and rosters.
- Nurse dashboard, vital signs recording and patient assessments.
- Prescriptions and a pharmacy queue.
- Laboratory requests and a diagnostic workbench.
- Emergency triage.

### Hospital operations
- Departments, wards and bed management.
- Housekeeping / cleaning tasks and asset maintenance.
- Staff rosters and doctor workload.
- Notification centre and a support desk.

### Finance and management
- Billing, accounting overview and configurable rates.
- Management reports: **revenue**, **clinical activity**, **doctor performance**, **asset utilisation** and a **full hospital report**.
- Manager and administrator dashboards with charts.

### Usability and robustness
- Built-in **chatbot** that answers common questions about appointments, billing, prescriptions and lab requests.
- **Multilingual interface:** English, Chinese (中文) and Bahasa Melayu, switchable at runtime.
- Accessibility helpers and a shared visual theme.
- Global exception handler so the application keeps running instead of crashing on unexpected errors.
- Demo data seeding so the system is usable from an empty `data/` folder.

---

## Architecture

The code is organised in layers under `com.hms`:

| Package | Responsibility |
|---|---|
| `model` | Domain classes (`User`, `Doctor`, `Nurse`, `Patient`, `Appointment`, `Billing`, `Ward`, `Bed`, ...) and interfaces such as `Billable` and `Identifiable` |
| `service` | Business logic and persistence for each entity (`AppointmentService`, `BillingService`, `UserService`, ...) built on a shared `BaseService` |
| `gui` | Swing windows (`LoginFrame`, `MainFrame`), a `PanelFactory`, and all role-specific panels under `gui.panels` |
| `gui.theme` / `gui.base` | Shared theme, reusable UI components, form builder and base panel |
| `security` | `AccessControl`: the single authorisation decision point |
| `report` | Report classes (`RevenueReport`, `ClinicalActivityReport`, ...) |
| `chatbot` | Rule-based `ChatbotEngine` |
| `i18n` | `Messages` and the `.properties` language bundles |
| `util` | `FileStorage`, `IdGenerator`, `Validator`, `UIHelper`, demo data seeding |

Object-oriented concepts used throughout: inheritance (`User` and its role subclasses), interfaces, encapsulation, polymorphism and separation of concerns between model, service and GUI.

## Data storage

Data lives in pipe-delimited text files in the `data/` folder (users, appointments, billing, prescriptions, lab requests, wards, beds, rosters, notifications, audit log and more). `FileStorage` locates the folder next to the Eclipse `.project` file, so the same data is used whether the project is run from Eclipse or IntelliJ IDEA.

On the first run with an empty folder the application creates a default administrator account and the default insurance networks, and fills in demonstration data.

---

## Project structure

```
HMS/
├── .project / .classpath      Eclipse project files
├── data/                      Text-file storage
└── HMS/
    ├── src/com/hms/           Application source code
    ├── test/com/hms/test/     Test and verification classes
    └── .idea/                 IntelliJ run configuration
```

## Getting started

**Requirements:** JDK 8 or newer. No external libraries are needed.

### Eclipse
1. `File > Import > General > Existing Projects into Workspace`.
2. Select the project root folder (the one containing `.project`) and click **Finish**.
3. Run `src/com/hms/Main.java` as a **Java Application**.

### IntelliJ IDEA
1. Create a new Java project from the existing sources and mark `HMS/src` as the sources root (and `HMS/test` as the tests root).
2. Run `com.hms.Main`, or use the included **HMS (Main)** run configuration if IntelliJ picks it up.

### Tests
The `test` folder contains test classes (RBAC, persistence, role workflows, robustness, GUI wiring). Run `com.hms.test.RunAllTests` to execute them.

---

## Notes
- This is a desktop application and needs a graphical display.
- The bundled accounts and records are **demonstration data only**. Do not reuse real passwords.
- Compiled output (`bin/`, `*.class`) is excluded through `.gitignore`.
