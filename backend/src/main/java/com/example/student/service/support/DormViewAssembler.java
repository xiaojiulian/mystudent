package com.example.student.service.support;

import com.example.student.entity.DormBuilding;
import com.example.student.entity.DormRoom;
import com.example.student.util.DictUtil;
import com.example.student.vo.DormAssignmentVO;
import com.example.student.vo.DormBedVO;
import com.example.student.vo.DormBuildingVO;
import com.example.student.vo.DormInResidenceOptionVO;
import com.example.student.vo.DormRoomVO;
import com.example.student.vo.DormStudentAssignVO;
import com.example.student.vo.DormTransferVO;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Map 行 / 实体 → VO 的统一装配（D-06/§7.7）。
 * 列别名统一 snake_case，兼容 MySQL 与 H2（DATABASE_TO_LOWER）的大小写差异。
 */
public final class DormViewAssembler {

    private DormViewAssembler() {
    }

    public static DormBuildingVO toBuildingVO(DormBuilding building) {
        return new DormBuildingVO(
                building.getId(),
                building.getBuildingNo(),
                building.getName(),
                building.getGender(),
                DictUtil.gender(building.getGender()),
                building.getFloors(),
                building.getStatus(),
                DictUtil.dormBuildingStatus(building.getStatus()),
                building.getRemark(),
                building.getCreatedAt()
        );
    }

    public static DormRoomVO toRoomVO(DormRoom room, DormBuilding building,
                                       int bedCount, int occupiedCount) {
        return new DormRoomVO(
                room.getId(),
                room.getBuildingId(),
                building == null ? null : building.getBuildingNo(),
                building == null ? null : building.getName(),
                room.getRoomNo(),
                room.getFloor(),
                room.getCapacity(),
                bedCount,
                occupiedCount,
                room.getGender(),
                DictUtil.gender(room.getGender()),
                room.getStatus(),
                DictUtil.dormRoomStatus(room.getStatus()),
                room.getRemark(),
                room.getCreatedAt()
        );
    }

    public static DormRoomVO toRoomVO(Map<String, Object> row) {
        return new DormRoomVO(
                asLong(row.get("id")),
                asLong(row.get("building_id")),
                asString(row.get("building_no")),
                asString(row.get("building_name")),
                asString(row.get("room_no")),
                asInteger(row.get("floor")),
                asInteger(row.get("capacity")),
                asInteger(row.get("bed_count")),
                asInteger(row.get("occupied_count")),
                asInteger(row.get("gender")),
                DictUtil.gender(asInteger(row.get("gender"))),
                asInteger(row.get("status")),
                DictUtil.dormRoomStatus(asInteger(row.get("status"))),
                asString(row.get("remark")),
                asDateTime(row.get("created_at"))
        );
    }

    public static DormBedVO toBedVO(Map<String, Object> row) {
        return new DormBedVO(
                asLong(row.get("id")),
                asLong(row.get("room_id")),
                asString(row.get("bed_no")),
                asInteger(row.get("status")),
                DictUtil.dormBedStatus(asInteger(row.get("status"))),
                asLong(row.get("assignment_id")),
                asLong(row.get("student_id")),
                asString(row.get("student_no")),
                asString(row.get("student_name")),
                asString(row.get("clazz_name")),
                asDateTime(row.get("check_in_at"))
        );
    }

    public static DormAssignmentVO toAssignmentVO(Map<String, Object> row) {
        String buildingNo = asString(row.get("building_no"));
        String roomNo = asString(row.get("room_no"));
        String bedNo = asString(row.get("bed_no"));
        return new DormAssignmentVO(
                asLong(row.get("id")),
                asLong(row.get("student_id")),
                asString(row.get("student_no")),
                asString(row.get("student_name")),
                asInteger(row.get("gender")),
                DictUtil.gender(asInteger(row.get("gender"))),
                asLong(row.get("clazz_id")),
                asString(row.get("clazz_name")),
                asLong(row.get("building_id")),
                buildingNo,
                asString(row.get("building_name")),
                asLong(row.get("room_id")),
                roomNo,
                asLong(row.get("bed_id")),
                bedNo,
                bedLabel(buildingNo, roomNo, bedNo),
                asDateTime(row.get("check_in_at")),
                asDateTime(row.get("check_out_at")),
                asInteger(row.get("status")),
                DictUtil.dormAssignmentStatus(asInteger(row.get("status"))),
                asString(row.get("operator_name")),
                asInteger(row.get("student_deleted")) != null && asInteger(row.get("student_deleted")) != 0,
                asDateTime(row.get("created_at"))
        );
    }

    public static DormStudentAssignVO toStudentAssignVO(Map<String, Object> row) {
        String buildingNo = asString(row.get("building_no"));
        String roomNo = asString(row.get("room_no"));
        String bedNo = asString(row.get("bed_no"));
        Long assignmentId = asLong(row.get("assignment_id"));
        Long bedId = asLong(row.get("bed_id"));
        Integer gender = asInteger(row.get("gender"));
        Integer status = asInteger(row.get("student_status"));
        return new DormStudentAssignVO(
                asLong(row.get("student_id")),
                asString(row.get("student_no")),
                asString(row.get("student_name")),
                gender,
                DictUtil.gender(gender),
                asLong(row.get("clazz_id")),
                asString(row.get("clazz_name")),
                status,
                DictUtil.studentStatus(status),
                assignmentId != null,
                assignmentId,
                bedId,
                buildingNo,
                roomNo,
                bedNo,
                bedLabel(buildingNo, roomNo, bedNo)
        );
    }

    public static DormInResidenceOptionVO toInResidenceVO(Map<String, Object> row) {
        String buildingNo = asString(row.get("building_no"));
        String roomNo = asString(row.get("room_no"));
        String bedNo = asString(row.get("bed_no"));
        return new DormInResidenceOptionVO(
                asLong(row.get("student_id")),
                asString(row.get("student_no")),
                asString(row.get("student_name")),
                asString(row.get("clazz_name")),
                asInteger(row.get("gender")),
                asLong(row.get("bed_id")),
                bedLabel(buildingNo, roomNo, bedNo)
        );
    }

    public static DormTransferVO toTransferVO(Map<String, Object> row) {
        return new DormTransferVO(
                asLong(row.get("id")),
                asLong(row.get("student_id")),
                asString(row.get("student_no")),
                asString(row.get("student_name")),
                asString(row.get("clazz_name")),
                asLong(row.get("from_bed_id")),
                bedLabel(asString(row.get("from_building_no")),
                        asString(row.get("from_room_no")), asString(row.get("from_bed_no"))),
                asLong(row.get("to_bed_id")),
                bedLabel(asString(row.get("to_building_no")),
                        asString(row.get("to_room_no")), asString(row.get("to_bed_no"))),
                asString(row.get("reason")),
                asInteger(row.get("status")),
                DictUtil.dormTransferStatus(asInteger(row.get("status"))),
                asLong(row.get("applicant_id")),
                asString(row.get("applicant_name")),
                asDateTime(row.get("created_at")),
                asLong(row.get("approver_id")),
                asString(row.get("approver_name")),
                asString(row.get("approve_remark")),
                asDateTime(row.get("approved_at"))
        );
    }

    /** 床位标签：楼栋编号-房号-床号，如 B01-101-1。 */
    public static String bedLabel(String buildingNo, String roomNo, String bedNo) {
        if (buildingNo == null && roomNo == null && bedNo == null) {
            return null;
        }
        return (buildingNo == null ? "-" : buildingNo)
                + "-" + (roomNo == null ? "-" : roomNo)
                + "-" + (bedNo == null ? "-" : bedNo);
    }

    public static Long asLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    public static Integer asInteger(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof Boolean bool) {
            return bool ? 1 : 0;
        }
        return Integer.valueOf(value.toString());
    }

    public static String asString(Object value) {
        return value == null ? null : value.toString();
    }

    public static LocalDateTime asDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime dateTime) {
            return dateTime;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().atStartOfDay();
        }
        String text = value.toString().trim();
        if (text.length() == 10) {
            return java.time.LocalDate.parse(text).atStartOfDay();
        }
        return LocalDateTime.parse(text.replace(' ', 'T'));
    }
}
