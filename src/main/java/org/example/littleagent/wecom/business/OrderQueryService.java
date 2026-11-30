package org.example.littleagent.wecom.business;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderQueryService {

    private final JdbcTemplate jdbcTemplate;
    private final OrderQueryProperties properties;

    public OrderQueryService(JdbcTemplate jdbcTemplate, OrderQueryProperties properties) {
        this.jdbcTemplate = jdbcTemplate;
        this.properties = properties;
    }

    public OrderQueryResult queryOrders(OrderDateRange range) {
        String tableName = validateIdentifier(properties.getTableName(), "tableName");
        String dateColumn = validateIdentifier(properties.getDateColumn(), "dateColumn");
        int detailLimit = Math.max(1, properties.getDetailLimit());

        String countSql = "select count(*) from " + tableName
                + " where " + dateColumn + " >= ? and " + dateColumn + " <= ?";
        Integer count = jdbcTemplate.queryForObject(
                countSql,
                Integer.class,
                Date.valueOf(range.startDate()),
                Date.valueOf(range.endDate())
        );

        String detailSql = "select purchase_order_id, bill_no, bill_date, description, total_amount, status, created "
                + "from " + tableName
                + " where " + dateColumn + " >= ? and " + dateColumn + " <= ?"
                + " order by " + dateColumn + " desc, created desc nulls last limit ?";

        List<OrderDetail> details = jdbcTemplate.query(
                detailSql,
                orderDetailRowMapper(),
                Date.valueOf(range.startDate()),
                Date.valueOf(range.endDate()),
                detailLimit
        );

        return new OrderQueryResult(range, count == null ? 0 : count, details, detailLimit);
    }

    private RowMapper<OrderDetail> orderDetailRowMapper() {
        return (resultSet, rowNum) -> new OrderDetail(
                resultSet.getString("purchase_order_id"),
                resultSet.getString("bill_no"),
                getLocalDate(resultSet, "bill_date"),
                resultSet.getString("description"),
                resultSet.getBigDecimal("total_amount"),
                getNullableInteger(resultSet, "status"),
                getLocalDateTime(resultSet, "created")
        );
    }

    private String validateIdentifier(String value, String fieldName) {
        if (!StringUtils.hasText(value) || !value.matches("[A-Za-z0-9_$.]+")) {
            throw new IllegalArgumentException("非法的数据库标识符: " + fieldName);
        }
        return value;
    }

    private LocalDate getLocalDate(ResultSet resultSet, String columnName) throws SQLException {
        Date date = resultSet.getDate(columnName);
        return date == null ? null : date.toLocalDate();
    }

    private LocalDateTime getLocalDateTime(ResultSet resultSet, String columnName) throws SQLException {
        java.sql.Timestamp timestamp = resultSet.getTimestamp(columnName);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private Integer getNullableInteger(ResultSet resultSet, String columnName) throws SQLException {
        int value = resultSet.getInt(columnName);
        return resultSet.wasNull() ? null : value;
    }
}
