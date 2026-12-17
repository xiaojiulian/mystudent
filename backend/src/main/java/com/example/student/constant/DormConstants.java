package com.example.student.constant;

/**
 * 宿舍模块状态码与上限常量（D-19：Service 禁止散落魔法数字）。
 * 与前端 `utils/constants.ts` 的宿舍字典、design.md §5.7 必须保持一致。
 */
public final class DormConstants {

    private DormConstants() {
    }

    /** 楼栋：1 启用 / 0 停用 */
    public static final int BUILDING_ENABLED = 1;
    public static final int BUILDING_DISABLED = 0;

    /** 房间：1 启用 / 0 停用 / 2 维修 */
    public static final int ROOM_ENABLED = 1;
    public static final int ROOM_DISABLED = 0;
    public static final int ROOM_MAINTENANCE = 2;

    /** 床位：0 空闲 / 1 已占用 / 2 维修停用 */
    public static final int BED_FREE = 0;
    public static final int BED_OCCUPIED = 1;
    public static final int BED_MAINTENANCE = 2;

    /** 住宿记录：1 在住 / 2 已退宿 / 3 已调出 */
    public static final int ASSIGNMENT_ACTIVE = 1;
    public static final int ASSIGNMENT_CHECKED_OUT = 2;
    public static final int ASSIGNMENT_TRANSFERRED_OUT = 3;

    /** 调宿申请：0 待审批 / 1 已通过 / 2 已驳回 / 3 已撤销 */
    public static final int TRANSFER_PENDING = 0;
    public static final int TRANSFER_APPROVED = 1;
    public static final int TRANSFER_REJECTED = 2;
    public static final int TRANSFER_CANCELLED = 3;

    /** 学生：1 在读 */
    public static final int STUDENT_ENROLLED = 1;

    public static final int MAX_PAGE_SIZE = 100;
    public static final int MAX_REASON_LENGTH = 200;
    public static final int MAX_IN_RESIDENCE_OPTIONS = 20;

    /** 性别：1 男 / 2 女 */
    public static final int GENDER_MALE = 1;
    public static final int GENDER_FEMALE = 2;
}
