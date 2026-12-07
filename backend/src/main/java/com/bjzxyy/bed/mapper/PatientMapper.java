package com.bjzxyy.bed.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bjzxyy.bed.domain.Patient;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;


@Mapper
public interface PatientMapper extends BaseMapper<Patient> {
    @Select("SELECT * FROM patient WHERE id = #{id} AND deleted = 0 FOR UPDATE")
    Patient lockById(Long id);

    @Select("SELECT * FROM patient WHERE phone_hash = #{hash} AND deleted = 0")
    List<Patient> findByPhoneHash(String hash);

    @Select("SELECT * FROM patient WHERE id_card_hash = #{hash} AND deleted = 0")
    List<Patient> findByIdCardHash(String hash);
}
