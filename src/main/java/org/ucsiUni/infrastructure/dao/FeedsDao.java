package org.ucsiUni.infrastructure.dao;

import org.ucsiUni.infrastructure.db.DaoBase;
import org.ucsiUni.infrastructure.db.Database;

import java.sql.Connection;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Student approval requests, service alerts, stop details and per-route fleet stats. */
public class FeedsDao extends DaoBase {

    public record RequestRow(long id, String name, String studentId, String institution, String email,
                             LocalDateTime submittedAt, String status) {
    }

    public record AlertRow(long id, String type, String route, String message, String showUntil,
                           LocalDateTime createdAt) {
    }

    public record StopRow(String stopName, String displayName, int distanceM, int walkMin,
                          String issueBadge, String issueNote) {
    }

    public record RouteStat(long routeId, String routeName, int vehicles, int inService, int trips7d, int departures) {
    }

    public record TodayTotals(int trips, java.math.BigDecimal revenue) {
    }

    public FeedsDao(Database database) {
        super(database);
    }

    // ---- student requests
    public List<RequestRow> requests(Connection c) {
        return query(c, "SELECT id, full_name, student_id, institution, email, submitted_at, status "
                + "FROM student_requests ORDER BY submitted_at DESC, id DESC",
                rs -> new RequestRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getTimestamp(6).toLocalDateTime(), rs.getString(7)));
    }

    public long insertRequest(Connection c, String name, String studentId, String institution, String email,
                              LocalDateTime submittedAt) {
        return insert(c, "INSERT INTO student_requests (full_name, student_id, institution, email, submitted_at, status) "
                + "VALUES (?, ?, ?, ?, ?, 'PENDING')", name, studentId, institution, email, Timestamp.valueOf(submittedAt));
    }

    /** True only if the row was still PENDING. */
    public boolean decideRequest(Connection c, long id, String newStatus) {
        return update(c, "UPDATE student_requests SET status = ? WHERE id = ? AND status = 'PENDING'", newStatus, id) == 1;
    }

    public String latestRequestStatus(Connection c, String studentId) {
        return queryOne(c, "SELECT status FROM student_requests WHERE student_id = ? ORDER BY id DESC LIMIT 1",
                rs -> rs.getString(1), studentId);
    }

    // ---- alerts
    public List<AlertRow> alerts(Connection c) {
        return query(c, "SELECT id, alert_type, route_label, message, show_until, created_at "
                + "FROM service_alerts ORDER BY id DESC",
                rs -> new AlertRow(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getString(5), rs.getTimestamp(6).toLocalDateTime()));
    }

    public long insertAlert(Connection c, String type, String route, String message, String showUntil,
                            LocalDateTime createdAt) {
        return insert(c, "INSERT INTO service_alerts (alert_type, route_label, message, show_until, created_at) "
                + "VALUES (?, ?, ?, ?, ?)", type, route, message, showUntil, Timestamp.valueOf(createdAt));
    }

    // ---- stops
    public List<StopRow> stops(Connection c) {
        return query(c, "SELECT stop_name, display_name, distance_m, walk_min, issue_badge, issue_note "
                + "FROM stop_info ORDER BY distance_m",
                rs -> new StopRow(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getInt(4),
                        rs.getString(5), rs.getString(6)));
    }

    public void insertStop(Connection c, StopRow s) {
        update(c, "INSERT INTO stop_info (stop_name, display_name, distance_m, walk_min, issue_badge, issue_note) "
                + "VALUES (?, ?, ?, ?, ?, ?)", s.stopName(), s.displayName(), s.distanceM(), s.walkMin(),
                s.issueBadge(), s.issueNote());
    }

    // ---- fleet stats per route (dashboard)
    public List<RouteStat> routeStats(Connection c) {
        return query(c, "SELECT r.id, r.route_name, "
                + "(SELECT COUNT(*) FROM vehicles v WHERE v.current_route_id = r.id), "
                + "(SELECT COUNT(*) FROM vehicles v WHERE v.current_route_id = r.id AND v.status = 'IN_SERVICE'), "
                + "(SELECT COUNT(*) FROM trip_records t WHERE t.route_id = r.id AND t.voided = 0 "
                + "AND t.boarded_at >= ?), "
                + "(SELECT COUNT(*) FROM schedules s WHERE s.route_id = r.id) FROM routes r ORDER BY r.id",
                rs -> new RouteStat(rs.getLong(1), rs.getString(2), rs.getInt(3), rs.getInt(4), rs.getInt(5),
                        rs.getInt(6)),
                Timestamp.valueOf(LocalDateTime.now().minusDays(7)));
    }

    /** Non-voided trips boarded today and the fare collected for them. */
    public TodayTotals todayTotals(Connection c) {
        return queryOne(c, "SELECT COUNT(*), COALESCE(SUM(fare), 0) FROM trip_records "
                + "WHERE voided = 0 AND boarded_at >= ?",
                rs -> new TodayTotals(rs.getInt(1), rs.getBigDecimal(2)),
                Timestamp.valueOf(LocalDate.now().atStartOfDay()));
    }
}
