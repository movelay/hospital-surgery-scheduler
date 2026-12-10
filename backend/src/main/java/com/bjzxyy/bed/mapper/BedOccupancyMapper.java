package com.bjzxyy.bed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bjzxyy.bed.domain.BedOccupancy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;


@Mapper
public interface BedOccupancyMapper extends BaseMapper<BedOccupancy> {
    @Select("SELECT * FROM bed_occupancy WHERE bed_id = #{bedId} AND status = 'ACTIVE' AND end_at IS NULL FOR UPDATE")
    BedOccupancy lockActiveByBed(Long bedId);

    @Select("SELECT * FROM bed_occupancy WHERE patient_id = #{patientId} AND status = 'ACTIVE' AND end_at IS NULL FOR UPDATE")
    BedOccupancy lockActiveByPatient(Long patientId);
}
