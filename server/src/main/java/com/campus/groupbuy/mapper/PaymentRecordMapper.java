package com.campus.groupbuy.mapper;

import com.campus.groupbuy.entity.PaymentRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Options;

public interface PaymentRecordMapper {

    /** out_trade_no 唯一索引：重复回调会在这里抛 DuplicateKeyException */
    @Insert("INSERT INTO payment_record(order_id, out_trade_no, amount, pay_status, callback_time) "
            + "VALUES (#{orderId}, #{outTradeNo}, #{amount}, #{payStatus}, #{callbackTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PaymentRecord record);
}
