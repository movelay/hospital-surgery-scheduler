package com.bjzxyy.bed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bjzxyy.bed.domain.Bed;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;


@Mapper
public interface BedMapper extends BaseMapper<Bed> {
    @Select("SELECT * FROM bed WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    Bed lockById(Long id);
}
