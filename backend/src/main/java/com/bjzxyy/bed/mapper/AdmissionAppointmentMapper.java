package com.bjzxyy.bed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bjzxyy.bed.domain.AdmissionAppointment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;


@Mapper
public interface AdmissionAppointmentMapper extends BaseMapper<AdmissionAppointment> {
    @Select("SELECT * FROM admission_appointment WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    AdmissionAppointment lockById(Long id);
}
