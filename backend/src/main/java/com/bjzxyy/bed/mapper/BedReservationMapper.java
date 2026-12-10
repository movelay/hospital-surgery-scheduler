package com.bjzxyy.bed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bjzxyy.bed.domain.BedReservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;


@Mapper
public interface BedReservationMapper extends BaseMapper<BedReservation> {
    @Select("SELECT * FROM bed_reservation WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    BedReservation lockById(Long id);
}
