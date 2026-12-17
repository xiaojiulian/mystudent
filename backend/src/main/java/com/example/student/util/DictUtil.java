package com.example.student.util;

import com.example.student.exception.BusinessException;

/**
 * 枚举中文标签（BR-11）：状态语义在服务端统一，输出与文档一致。
 */
public final class DictUtil {

    private DictUtil() {
    }

    /** 学籍状态：1 在读 2 休学 3 毕业 4 退学 */
    public static String studentStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "在读";
            case 2 -> "休学";
            case 3 -> "毕业";
            case 4 -> "退学";
            default -> "未知";
        };
    }

    /** 性别：1 男 2 女 */
    public static String gender(Integer gender) {
        if (gender == null) {
            return null;
        }
        return switch (gender) {
            case 1 -> "男";
            case 2 -> "女";
            default -> "未知";
        };
    }

    /** 选课状态：1 已选 2 已退 */
    public static String enrollmentStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "已选";
            case 2 -> "已退";
            default -> "未知";
        };
    }

    /** 请假状态：0 待审批 1 已通过 2 已驳回 3 已撤销 */
    public static String leaveStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 0 -> "待审批";
            case 1 -> "已通过";
            case 2 -> "已驳回";
            case 3 -> "已撤销";
            default -> "未知";
        };
    }

    /** 考勤状态：1 出勤 2 迟到 3 请假 4 缺勤 */
    public static String attendanceStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "出勤";
            case 2 -> "迟到";
            case 3 -> "请假";
            case 4 -> "缺勤";
            default -> "未知";
        };
    }

    /** 课程类型：1 必修 2 选修 */
    public static String courseType(Integer type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case 1 -> "必修";
            case 2 -> "选修";
            default -> "未知";
        };
    }

    /** 公告状态：1 已发布 0 已撤回 */
    public static String announcementStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "已发布";
            case 0 -> "已撤回";
            default -> "未知";
        };
    }

    /** 楼栋状态：1 启用 0 停用 */
    public static String dormBuildingStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "启用";
            case 0 -> "停用";
            default -> "未知";
        };
    }

    /** 房间状态：1 启用 0 停用 2 维修 */
    public static String dormRoomStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "启用";
            case 0 -> "停用";
            case 2 -> "维修";
            default -> "未知";
        };
    }

    /** 床位状态：0 空闲 1 已占用 2 维修停用 */
    public static String dormBedStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 0 -> "空闲";
            case 1 -> "已占用";
            case 2 -> "维修停用";
            default -> "未知";
        };
    }

    /** 住宿状态：1 在住 2 已退宿 3 已调出 */
    public static String dormAssignmentStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 1 -> "在住";
            case 2 -> "已退宿";
            case 3 -> "已调出";
            default -> "未知";
        };
    }

    /** 调宿状态：0 待审批 1 已通过 2 已驳回 3 已撤销 */
    public static String dormTransferStatus(Integer status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case 0 -> "待审批";
            case 1 -> "已通过";
            case 2 -> "已驳回";
            case 3 -> "已撤销";
            default -> "未知";
        };
    }

    public static void requireRange(Integer value, int min, int max, String label) {
        if (value == null || value < min || value > max) {
            throw new BusinessException(400, label + "取值不合法");
        }
    }
}
