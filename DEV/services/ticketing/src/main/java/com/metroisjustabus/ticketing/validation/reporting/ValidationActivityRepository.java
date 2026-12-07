package com.metroisjustabus.ticketing.validation.reporting;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.SqlArrayValue;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class ValidationActivityRepository {
    private static final String FROM_AND_PERIOD = """
            FROM ticket_validations v
            JOIN tickets t ON t.id = v.ticket_id
            JOIN ticket_types tt ON tt.id = t.ticket_type_id
            WHERE v.outcome = 'ACCEPTED'
                AND v.validated_at >= :fromInstant AND v.validated_at < :toInstant
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ValidationActivityRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ValidationActivityReport readPage(ValidationActivityQuery query, List<UUID> lineTrips) {
        var filter = new StringBuilder(FROM_AND_PERIOD);
        var parameters = new MapSqlParameterSource()
                .addValue("fromInstant", OffsetDateTime.ofInstant(query.from(), ZoneOffset.UTC))
                .addValue("toInstant", OffsetDateTime.ofInstant(query.to(), ZoneOffset.UTC));
        if (query.plannedTripId() != null) {
            filter.append(" AND v.planned_trip_id = :plannedTripId");
            parameters.addValue("plannedTripId", query.plannedTripId());
        } else if (lineTrips != null) {
            // The service checks membership first for requests combining the line and trip filters.
            filter.append(" AND v.planned_trip_id = ANY(:lineTrips)");
            parameters.addValue("lineTrips", new SqlArrayValue("uuid", lineTrips.toArray()));
        }
        if (query.ticketTypeId() != null) {
            filter.append(" AND t.ticket_type_id = :ticketTypeId");
            parameters.addValue("ticketTypeId", query.ticketTypeId());
        }

        Totals totals = jdbc.queryForObject("SELECT COUNT(*) AS validations, COUNT(DISTINCT v.ticket_id) AS tickets "
                        + filter, parameters,
                (row, index) -> new Totals(row.getLong("validations"), row.getLong("tickets")));
        parameters.addValue("pageSize", query.size()).addValue("offset", (long) query.page() * query.size());

        List<ValidationActivityReport.Item> items = jdbc.query("""
                SELECT v.id, v.validated_at, v.planned_trip_id, v.service_date, tt.id AS type_id,
                    tt.code AS type_code, tt.name AS type_name
                """ + filter + " ORDER BY v.validated_at DESC, v.id DESC LIMIT :pageSize OFFSET :offset",
                parameters, (row, index) -> new ValidationActivityReport.Item(
                        row.getObject("id", UUID.class),
                        row.getObject("validated_at", OffsetDateTime.class).toInstant(),
                        row.getObject("planned_trip_id", UUID.class), row.getObject("service_date", LocalDate.class),
                        row.getObject("type_id", UUID.class), row.getString("type_code"), row.getString("type_name")));

        return new ValidationActivityReport(items, query.page(), query.size(), totals.validations(), totals.tickets());
    }

    private record Totals(long validations, long tickets) { }
}
