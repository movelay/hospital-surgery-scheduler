package com.bjzxyy.bed;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.domain.SysRole;
import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.domain.SysUserRole;
import com.bjzxyy.bed.mapper.SysRoleMapper;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.mapper.SysUserRoleMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationSupport {
    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected ObjectMapper objectMapper;
    @Autowired
    protected SysUserMapper userMapper;
    @Autowired
    protected SysRoleMapper roleMapper;
    @Autowired
    protected SysUserRoleMapper userRoleMapper;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void ensureUsers() {
        ensure("opd_doc", "门诊测试医生", "OUTPATIENT_DOCTOR", false);
        ensure("director", "科主任测试", "DIRECTOR", false);
        ensure("nurse01", "护士测试", "NURSE", false);
        ensure("head_nurse", "护士长测试", "HEAD_NURSE", false);
        ensure("admin", "管理员测试", "ADMIN", false);
        ensure("fresh_doc", "待改密医生", "OUTPATIENT_DOCTOR", true);
    }

    protected void ensure(String username, String realName, String roleCode, boolean mustChange) {
        SysUser existing = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (existing != null) {
            return;
        }
        SysRole role = roleMapper.selectOne(Wrappers.<SysRole>lambdaQuery().eq(SysRole::getCode, roleCode));
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode("Test_Pass_2026"));
        user.setRealName(realName);
        user.setDeptName("心血管内科");
        user.setEnabled(1);
        user.setMustChangePassword(mustChange ? 1 : 0);
        user.setFailedAttempts(0);
        user.setSessionVersion(0);
        userMapper.insert(user);
        SysUserRole link = new SysUserRole();
        link.setUserId(user.getId());
        link.setRoleId(role.getId());
        userRoleMapper.insert(link);
    }

    protected String token(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType("application/json")
                        .content("{\"username\":\"" + username + "\",\"password\":\"Test_Pass_2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("token").asText();
    }

    protected JsonNode data(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
    }
}
