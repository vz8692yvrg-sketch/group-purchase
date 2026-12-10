package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.StockLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;

public interface StockLogMapper {

    @Insert("INSERT INTO stock_log(activity_id, order_id, source, before_stock, after_stock) "
            + "VALUES (#{activityId}, #{orderId}, #{source}, #{beforeStock}, #{afterStock})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(StockLog log);
}
