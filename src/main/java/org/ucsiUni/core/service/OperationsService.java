package org.ucsiUni.core.service;

import org.ucsiUni.core.model.DayType;
import org.ucsiUni.core.model.Route;
import org.ucsiUni.core.model.RouteStop;
import org.ucsiUni.core.model.Schedule;
import org.ucsiUni.infrastructure.dao.FeedsDao;
import org.ucsiUni.infrastructure.dao.RouteDao;
import org.ucsiUni.infrastructure.dao.ScheduleDao;
import org.ucsiUni.infrastructure.db.DaoBase;
import org.ucsiUni.infrastructure.db.Database;
import org.ucsiUni.shared.AppException;
import org.ucsiUni.shared.Money;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Operations feed read from the database: student approval queue, service alerts, nearest stops
 * (next departures come from the real schedules), journey planning and the dashboard health widgets.
 * Name kept for the existing screens; nothing here is canned any more.
 *
 * The user location is fixed at UCSI University (product decision for the demo).
 * Note: blocking JDBC calls (small local queries); wrap in Async if a remote DB is used.
 */
public final class OperationsService {

    public enum RequestStatus { PENDING("Pending"), APPROVED("Approved"), REJECTED("Rejected");
        private final String l; RequestStatus(String l) { this.l = l; } public String label() { return l; } }
    public enum AlertType { DELAY("Delay"), DISRUPTION("Disruption"), ACCESS("Access"), INFO("Info");
        private final String l; AlertType(String l) { this.l = l; } public String label() { return l; } }
    public enum StopStatus { NORMAL("Normal"), ACCESS("Access"), DELAYED("Delayed");
        private final String l; StopStatus(String l) { this.l = l; } public String label() { return l; } }
    public enum RouteStatus { NORMAL("Normal"), DELAYED("Delayed"), DISRUPTED("Disrupted");
        private final String l; RouteStatus(String l) { this.l = l; } public String label() { return l; } }
    public enum StepState { DONE("Done"), DUE("Due");
        private final String l; StepState(String l) { this.l = l; } public String label() { return l; } }

    public record StudentRequest(String id, String name, String studentId, String institution, String email,
                                 String submitted, String ago, RequestStatus status) {}
    public record Alert(String id, AlertType type, String route, String message, String showUntil) {}
    public record Departure(String code, String destination, String eta) {}
    public record NearStop(int order, String name, String distance, String walk, List<Departure> departures,
                           String summaryLine, String summaryEta, String badge, StopStatus status, String note) {}
    public record RouteHealth(String route, RouteStatus status, int trips7d, int departures, int vehicles) {}
    public record NetworkHealth(String tripsToday, String revenueToday, int openIncidents, String incidentsNote,
                                List<RouteHealth> routes) {}
    public record SuggestedRoute(String times, String detail, String tag, String price) {}
    public record QuickItem(String label, String value) {}
    public record VerifStep(String title, String detail, StepState state, String badge) {}
    public record StudentDetail(String label, String value) {}
    public record PassExtras(String holderName, String institution, String studentId, String balance,
                             String validUntil, String renewNote, String statusLabel, String standardFare,
                             String studentFare, String fareNote, List<VerifStep> steps) {}

    private static final String INST = "UCSI University";
    private static final String LOCATION_STOP = "UCSI University";
    private static final DateTimeFormatter SUBMITTED = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm");

    private final Database database;
    private final RouteDao routeDao;
    private final ScheduleDao scheduleDao;
    private final FeedsDao feedsDao;

    public OperationsService(Database database) {
        this.database = database;
        this.routeDao = new RouteDao(database);
        this.scheduleDao = new ScheduleDao(database);
        this.feedsDao = new FeedsDao(database);
    }

    private <T> T read(Function<Connection, T> work) {
        try (Connection connection = database.getConnection()) {
            return work.apply(connection);
        } catch (SQLException e) {
            throw new AppException("Cannot load data. Please try again.", e);
        }
    }

    // ---------------------------------------------------------------- student approvals
    public List<StudentRequest> studentRequests() {
        return read(c -> feedsDao.requests(c).stream().map(OperationsService::toRequest).toList());
    }

    public List<StudentRequest> pendingRequests() {
        return studentRequests().stream().filter(q -> q.status() == RequestStatus.PENDING).toList();
    }

    public int pendingCount() { return pendingRequests().size(); }

    public boolean approve(String id) { return decide(id, "APPROVED"); }

    public boolean reject(String id) { return decide(id, "REJECTED"); }

    private boolean decide(String id, String status) {
        long key = DaoBase.parseId(id == null ? "" : id.replace("REQ-", ""), "Request id");
        return read(c -> feedsDao.decideRequest(c, key, status));
    }

    /** NONE, PENDING, APPROVED or REJECTED for this student id (latest request). */
    public String verificationStatus(String studentId) {
        if (blank(studentId)) return "NONE";
        String s = read(c -> feedsDao.latestRequestStatus(c, studentId));
        return s == null ? "NONE" : s;
    }

    /**
     * The student presses "Verify" (no document upload): a PENDING request lands in the admin queue.
     * @return false if a request is already pending or approved
     */
    public boolean requestVerification(String name, String studentId, String institution, String email) {
        if (blank(name) || blank(studentId)) throw new IllegalArgumentException("student name and id required");
        String current = verificationStatus(studentId);
        if ("PENDING".equals(current) || "APPROVED".equals(current)) return false;
        read(c -> feedsDao.insertRequest(c, name, studentId, blank(institution) ? INST : institution,
                blank(email) ? "unknown@student.ucsi.edu.my" : email, LocalDateTime.now()));
        return true;
    }

    private static StudentRequest toRequest(FeedsDao.RequestRow r) {
        return new StudentRequest("REQ-" + r.id(), r.name(), r.studentId(), r.institution(), r.email(),
                r.submittedAt().format(SUBMITTED), ago(r.submittedAt()), RequestStatus.valueOf(r.status()));
    }

    private static String ago(LocalDateTime t) {
        long hours = ChronoUnit.HOURS.between(t, LocalDateTime.now());
        if (hours < 1) return "Just now";
        if (hours < 24) return hours + " h ago";
        if (hours < 48) return "Yesterday";
        return (hours / 24) + " days ago";
    }

    // ---------------------------------------------------------------- alerts
    public List<Alert> alerts() {
        return read(c -> feedsDao.alerts(c).stream().map(OperationsService::toAlert).toList());
    }

    public Alert publish(AlertType type, String route, String message, String showUntil) {
        if (type == null || blank(route) || blank(message) || blank(showUntil))
            throw new IllegalArgumentException("type, route, message, showUntil required");
        return read(c -> {
            long id = feedsDao.insertAlert(c, type.name(), route.trim(), message.trim(), showUntil.trim(),
                    LocalDateTime.now());
            return new Alert("ALR-" + id, type, route.trim(), message.trim(), showUntil.trim());
        });
    }

    private static Alert toAlert(FeedsDao.AlertRow a) {
        return new Alert("ALR-" + a.id(), AlertType.valueOf(a.type()), a.route(), a.message(), a.showUntil());
    }

    private static boolean blank(String s) { return s == null || s.isBlank(); }

    /** Two latest notices for the passenger home page. */
    public List<Alert> homeAlerts() {
        return alerts().stream().limit(2)
                .map(a -> new Alert(a.id(), a.type(), a.route(), a.route() + ": " + a.message(), "")).toList();
    }

    // ---------------------------------------------------------------- nearest stops
    public String userLocation() { return "UCSI University, Jalan Menara Gading"; }

    public String userAddressLine() {
        return "UCSI University · Jalan Menara Gading, Taman Connaught, 56000 Cheras";
    }

    public String updatedAt() { return LocalTime.now().format(HHMM); }

    private record Dep(int minutes, String vehicle, String destination) {}

    public List<NearStop> nearestStops() {
        return read(c -> {
            List<Route> routes = routeDao.findAll(c);
            List<FeedsDao.AlertRow> delays = feedsDao.alerts(c).stream()
                    .filter(a -> "DELAY".equals(a.type())).toList();
            LocalTime now = LocalTime.now();
            List<NearStop> out = new ArrayList<>();
            int order = 0;
            for (FeedsDao.StopRow stop : feedsDao.stops(c)) {
                List<Dep> deps = new ArrayList<>();
                boolean delayed = false;
                String delayNote = null;
                for (Route route : routes) {
                    RouteStop at = stopOf(route, stop.stopName());
                    if (at == null) continue;
                    boolean last = at.getSequence() == route.getStops().size();
                    String destination = last ? route.getStartPoint() : route.getEndPoint();
                    for (Schedule s : scheduleDao.findByRouteId(c, DaoBase.parseId(route.getRouteId(), "Route id"))) {
                        if (!runsToday(s.getDayType())) continue;
                        LocalTime at2 = s.getDepartureTime().plusMinutes(at.getOffsetMinutes());
                        deps.add(new Dep(minutesUntil(at2, now), s.getVehicle().getVehicleName(), destination));
                    }
                    for (FeedsDao.AlertRow a : delays) {
                        if (a.route().equalsIgnoreCase(route.getRouteName())) {
                            delayed = true;
                            delayNote = a.message();
                        }
                    }
                }
                deps.sort(Comparator.comparingInt(Dep::minutes));
                List<Departure> shown = deps.stream().limit(2)
                        .map(d -> new Departure(d.vehicle(), d.destination(), etaText(d.minutes()))).toList();
                boolean access = stop.issueBadge() != null;
                StopStatus status = access ? StopStatus.ACCESS : delayed ? StopStatus.DELAYED : StopStatus.NORMAL;
                String badge = access ? stop.issueBadge() : status.label();
                String note = access ? stop.issueNote() : delayed ? delayNote : "No issues";
                String line = shown.isEmpty() ? "No service today"
                        : shown.get(0).code() + " to " + shown.get(0).destination();
                String eta = shown.isEmpty() ? "-" : shown.get(0).eta();
                out.add(new NearStop(++order, stop.displayName(), distanceText(stop.distanceM()),
                        stop.walkMin() + " min walk", shown, line, eta, badge, status, note));
            }
            return out;
        });
    }

    private static String distanceText(int meters) {
        return meters >= 1000 ? String.format(Locale.ENGLISH, "%.1f km", meters / 1000.0) : meters + " m";
    }

    private static String etaText(int minutes) {
        return minutes < 60 ? minutes + " min" : (minutes / 60) + " h " + (minutes % 60) + " min";
    }

    private static int minutesUntil(LocalTime departs, LocalTime now) {
        int m = (int) ChronoUnit.MINUTES.between(now, departs);
        return m < 0 ? m + 24 * 60 : m;
    }

    private static boolean runsToday(DayType type) {
        DayOfWeek d = LocalDate.now().getDayOfWeek();
        boolean weekend = d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY;
        return type == DayType.DAILY || (weekend ? type == DayType.WEEKEND : type == DayType.WEEKDAY);
    }

    private static RouteStop stopOf(Route route, String name) {
        for (RouteStop s : route.getStops()) {
            if (s.getName().equalsIgnoreCase(name)) return s;
        }
        return null;
    }

    // ---------------------------------------------------------------- plan journey
    public List<SuggestedRoute> plan(String from, String to, String date, String departAt) {
        if (blank(from) || blank(to)) throw new IllegalArgumentException("from and to required");
        LocalTime start;
        try {
            start = LocalTime.parse(departAt == null ? "" : departAt.trim(), HHMM);
        } catch (RuntimeException e) {
            start = LocalTime.now();
        }
        final LocalTime earliest = start;
        record Option(LocalTime departs, LocalTime arrives, int minutes, String vehicle, String price) {}
        List<Option> options = read(c -> {
            List<Option> found = new ArrayList<>();
            for (Route route : routeDao.findAll(c)) {
                RouteStop a = matchStop(route, from);
                RouteStop b = matchStop(route, to);
                if (a == null || b == null || a.getSequence() >= b.getSequence()) continue;
                int minutes = b.getOffsetMinutes() - a.getOffsetMinutes();
                for (Schedule s : scheduleDao.findByRouteId(c, DaoBase.parseId(route.getRouteId(), "Route id"))) {
                    if (!runsToday(s.getDayType())) continue;
                    LocalTime departs = s.getDepartureTime().plusMinutes(a.getOffsetMinutes());
                    if (departs.isBefore(earliest)) continue;
                    found.add(new Option(departs, departs.plusMinutes(minutes), minutes,
                            s.getVehicle().getVehicleName(), Money.display(route.getBaseFare())));
                }
            }
            return found;
        });
        options.sort(Comparator.comparing(Option::arrives).thenComparing(Option::departs));
        List<SuggestedRoute> out = new ArrayList<>();
        for (int i = 0; i < Math.min(2, options.size()); i++) {
            Option o = options.get(i);
            out.add(new SuggestedRoute(o.departs().format(HHMM) + " → " + o.arrives().format(HHMM) + " · " + o.minutes() + " min",
                    o.vehicle() + " direct · no change", i == 0 ? "Fastest" : "Next bus", o.price()));
        }
        return out;
    }

    private static RouteStop matchStop(Route route, String text) {
        String q = text.trim().toLowerCase(Locale.ROOT);
        for (RouteStop s : route.getStops()) {
            if (s.getName().toLowerCase(Locale.ROOT).contains(q)) return s;
        }
        return null;
    }

    public List<QuickItem> quickItems() {
        String to = read(c -> routeDao.findAll(c).stream()
                .filter(r -> r.getStartPoint().equalsIgnoreCase(LOCATION_STOP))
                .map(Route::getEndPoint).findFirst().orElse(""));
        int notices = alerts().size();
        return List.of(new QuickItem("From", "UCSI University (current location)"), new QuickItem("To", to),
                new QuickItem("Date", "Today"), new QuickItem("Depart at", updatedAt()),
                new QuickItem("Service alerts", String.valueOf(notices)));
    }

    // ---------------------------------------------------------------- admin dashboard
    /** Dashboard numbers, all counted from the database (trips, fares, timetable, fleet, notices). */
    public NetworkHealth networkHealth() {
        return read(c -> {
            List<FeedsDao.AlertRow> alerts = feedsDao.alerts(c);
            List<RouteHealth> rows = new ArrayList<>();
            for (FeedsDao.RouteStat r : feedsDao.routeStats(c)) {
                boolean disrupted = alerts.stream().anyMatch(a -> "DISRUPTION".equals(a.type())
                        && a.route().equalsIgnoreCase(r.routeName()));
                boolean delayed = alerts.stream().anyMatch(a -> "DELAY".equals(a.type())
                        && a.route().equalsIgnoreCase(r.routeName()));
                rows.add(new RouteHealth(r.routeName(),
                        disrupted ? RouteStatus.DISRUPTED : delayed ? RouteStatus.DELAYED : RouteStatus.NORMAL,
                        r.trips7d(), r.departures(), r.vehicles()));
            }
            long open = alerts.stream().filter(a -> "DELAY".equals(a.type()) || "DISRUPTION".equals(a.type())).count();
            long fresh = alerts.stream().filter(a -> ("DELAY".equals(a.type()) || "DISRUPTION".equals(a.type()))
                    && a.createdAt().isAfter(LocalDateTime.now().minusHours(24))).count();
            FeedsDao.TodayTotals today = feedsDao.todayTotals(c);
            return new NetworkHealth(String.valueOf(today.trips()), Money.display(today.revenue()),
                    (int) open, fresh + " new", rows);
        });
    }

    // ---------------------------------------------------------------- student
    private static LocalDate nextReverification() {
        LocalDate today = LocalDate.now();
        LocalDate d = LocalDate.of(today.getYear(), 6, 30);
        return d.isBefore(today) ? d.plusYears(1) : d;
    }

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    public List<VerifStep> verificationSteps(String studentId) {
        String status = verificationStatus(studentId);
        boolean hasId = !blank(studentId);
        LocalDate due = nextReverification();
        VerifStep details = new VerifStep("Student details",
                hasId ? "Student ID on file · " + studentId : "No student ID on file",
                hasId ? StepState.DONE : StepState.DUE, hasId ? "Done" : "Missing");
        VerifStep request = switch (status) {
            case "PENDING" -> new VerifStep("Verification request", "Waiting for PTS admin approval",
                    StepState.DUE, "Pending");
            case "APPROVED" -> new VerifStep("Verification request", "Approved by PTS admin", StepState.DONE, "Approved");
            case "REJECTED" -> new VerifStep("Verification request", "Rejected by PTS admin. You can request again",
                    StepState.DUE, "Rejected");
            default -> new VerifStep("Verification request", "Press Verify to send your request to PTS admin",
                    StepState.DUE, "Not sent");
        };
        VerifStep annual = new VerifStep("Annual re-verification",
                "Verify again before " + due.format(DMY), StepState.DUE,
                "Due " + due.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)));
        return List.of(details, request, annual);
    }

    public List<StudentDetail> studentDetails(String name, String studentId, String institution, String email) {
        return List.of(new StudentDetail("Name", name), new StudentDetail("Student ID", blank(studentId) ? "—" : studentId),
            new StudentDetail("Institution", blank(institution) ? "—" : institution),
            new StudentDetail("Login name", blank(email) ? "—" : email),
            new StudentDetail("Discount", "20% on every fare"),
            new StudentDetail("Valid until", nextReverification().format(DMY)));
    }

    /** Fare comparison uses the real base fare of the UCSI route; the student discount is the fixed 20%. */
    public PassExtras studentPassExtras(String holderName, String institution, String studentId) {
        java.math.BigDecimal fare = read(c -> routeDao.findAll(c).stream()
                .filter(r -> r.getStartPoint().equalsIgnoreCase(LOCATION_STOP))
                .map(Route::getBaseFare).findFirst().orElse(java.math.BigDecimal.ZERO));
        String routeName = read(c -> routeDao.findAll(c).stream()
                .filter(r -> r.getStartPoint().equalsIgnoreCase(LOCATION_STOP))
                .map(Route::getRouteName).findFirst().orElse("UCSI route"));
        LocalDate due = nextReverification();
        List<VerifStep> steps = new ArrayList<>();
        int i = 0;
        for (VerifStep s : verificationSteps(studentId)) {
            steps.add(new VerifStep(++i + ". " + s.title(), "", s.state(), s.badge()));
        }
        boolean verified = steps.get(1).state() == StepState.DONE;
        long months = ChronoUnit.MONTHS.between(LocalDate.now(), due);
        return new PassExtras(holderName, blank(institution) ? INST : institution, blank(studentId) ? "—" : studentId,
                "RM 0.00", "Valid until " + due.format(DMY) + " · renew in " + months + " months",
                "renew in " + months + " months", verified ? "Student status verified" : "Not verified yet",
                Money.display(fare),
                Money.display(fare.multiply(new java.math.BigDecimal("0.80"))),
                routeName + ". Valid on all UB buses, every day.", steps);
    }
}
