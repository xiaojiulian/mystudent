package com.example.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.student.entity.DormBuilding;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DormBuildingMapper extends BaseMapper<DormBuilding> {

    /** 锁定楼栋行（并发分配/编辑串行化，锁顺序见 design §7.6）。 */
    @Select("SELECT * FROM dorm_building WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    DormBuilding lockById(@Param("id") Long id);
}
