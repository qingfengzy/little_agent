package org.example.littleagent.wecom.business;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.Optional;

@Service
public class BusinessQueryService {

    private static final Logger log = LoggerFactory.getLogger(BusinessQueryService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final BusinessQueryParser parser;
    private final OrderQueryService orderQueryService;
    private final OrderQueryProperties properties;

    public BusinessQueryService(
            BusinessQueryParser parser,
            OrderQueryService orderQueryService,
            OrderQueryProperties properties
    ) {
        this.parser = parser;
        this.orderQueryService = orderQueryService;
        this.properties = properties;
    }

    public Optional<String> handleBusinessQuery(String message) {
        Optional<BusinessQueryCommand> command = parser.parse(message);
        if (command.isEmpty()) {
            if (parser.needsOrderRangeDetails(message)) {
                return Optional.of("可以查订单，但请把时间范围说清楚，比如：查今天的订单数和明细，或者查 2026-06-01 到 2026-06-12 的订单明细。");
            }
            return Optional.empty();
        }
        if (!properties.isEnabled()) {
            return Optional.of("订单查询示例已经接好了。把 WECOM_ORDER_QUERY_ENABLED=true 和数据库连接配置好后，就能直接查指定时间段的订单数和明细。");
        }

        if (BusinessQueryCommand.ORDER_QUERY.equals(command.get().type())) {
            try {
                OrderQueryResult result = orderQueryService.queryOrders(command.get().dateRange());
                return Optional.of(buildOrderQueryReply(result));
            } catch (DataAccessException | IllegalArgumentException exception) {
                log.error("order query failed", exception);
                return Optional.of("订单查询已经走到数据库层了，但当前表或字段配置还不对。请检查 WECOM_ORDER_TABLE_NAME、WECOM_ORDER_DATE_COLUMN 和数据库连接。");
            }
        }

        return Optional.empty();
    }

    private String buildOrderQueryReply(OrderQueryResult result) {
        StringBuilder reply = new StringBuilder();
        reply.append(result.range().label())
                .append("的订单数是 ")
                .append(result.totalCount())
                .append(" 单。");

        if (result.details().isEmpty()) {
            reply.append(System.lineSeparator()).append("当前时间段没有查到订单明细。");
            return reply.toString();
        }

        reply.append(System.lineSeparator()).append("订单明细：");
        int index = 1;
        for (OrderDetail detail : result.details()) {
            reply.append(System.lineSeparator())
                    .append(index++)
                    .append(". 单号=").append(defaultValue(detail.billNo(), detail.purchaseOrderId()))
                    .append("，日期=").append(detail.billDate() == null ? "-" : detail.billDate().format(DATE_FORMATTER))
                    .append("，金额=").append(detail.totalAmount() == null ? "-" : detail.totalAmount().toPlainString())
                    .append("，状态=").append(detail.status() == null ? "-" : detail.status());
            if (detail.description() != null && !detail.description().isBlank()) {
                reply.append("，描述=").append(detail.description());
            }
        }

        if (result.totalCount() > result.details().size()) {
            reply.append(System.lineSeparator())
                    .append("当前仅展示前 ")
                    .append(result.details().size())
                    .append(" 条，剩余 ")
                    .append(result.totalCount() - result.details().size())
                    .append(" 条未展开。");
        }
        return reply.toString();
    }

    private String defaultValue(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
