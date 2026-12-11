package com.campus.groupbuy.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 参团成员（详情页「谁在这个团里」用）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ParticipantVO {

    /** 脱敏后的昵称，例如「王**」 */
    private String name;
    /** 头像地址，可能为空 */
    private String avatar;
}
