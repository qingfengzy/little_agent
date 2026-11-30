package org.example.littleagent.wecom.business;

public record BusinessQueryCommand(String type, OrderDateRange dateRange) {

    public static final String ORDER_QUERY = "orderQuery";
}
