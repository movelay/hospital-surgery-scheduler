package com.bjzxyy.bed.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.bjzxyy.bed.common.BusinessException;
import com.bjzxyy.bed.common.Perms;
import com.bjzxyy.bed.crypto.FieldCrypto;
import com.bjzxyy.bed.domain.Bed;
import com.bjzxyy.bed.domain.MedicalGroup;
import com.bjzxyy.bed.domain.Room;
import com.bjzxyy.bed.domain.SysDict;
import com.bjzxyy.bed.domain.SysPermission;
import com.bjzxyy.bed.domain.SysRole;
import com.bjzxyy.bed.domain.SysRolePermission;
import com.bjzxyy.bed.domain.SysUser;
import com.bjzxyy.bed.domain.SysUserRole;
import com.bjzxyy.bed.domain.Ward;
import com.bjzxyy.bed.dto.SystemModels;
import com.bjzxyy.bed.mapper.BedMapper;
import com.bjzxyy.bed.mapper.MedicalGroupMapper;
import com.bjzxyy.bed.mapper.RoomMapper;
import com.bjzxyy.bed.mapper.SysDictMapper;
import com.bjzxyy.bed.mapper.SysPermissionMapper;
import com.bjzxyy.bed.mapper.SysRoleMapper;
import com.bjzxyy.bed.mapper.SysRolePermissionMapper;
import com.bjzxyy.bed.mapper.SysUserMapper;
import com.bjzxyy.bed.mapper.SysUserRoleMapper;
import com.bjzxyy.bed.mapper.WardMapper;
import com.bjzxyy.bed.security.AuthContext;
import com.bjzxyy.bed.security.PasswordPolicy;
import com.bjzxyy.bed.security.PermissionGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SystemService {
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysRolePermissionMapper rolePermissionMapper;
    private final SysPermissionMapper permissionMapper;
    private final SysDictMapper dictMapper;
    private final WardMapper wardMapper;
    private final RoomMapper roomMapper;
    private final BedMapper bedMapper;
    private final MedicalGroupMapper groupMapper;
    private final PasswordEncoder passwordEncoder;
    private final ConfigService configService;
    private final FieldCrypto crypto;
    private final AuditService auditService;
    private final JdbcTemplate jdbc;

    public List<SysUser> users() {
        PermissionGuard.require(Perms.USER_MANAGE);
        List<SysUser> users = userMapper.selectList(Wrappers.<SysUser>lambdaQuery().orderByAsc(SysUser::getId));
        users.forEach(user -> {
            user.setPasswordHash(null);
            user.setPhoneEnc(null);
            user.setPhoneHash(null);
            user.setRoleIds(jdbc.queryForList("SELECT role_id FROM sys_user_role WHERE user_id = ?", Long.class, user.getId()));
        });
        return users;
    }

    @Transactional
    public SysUser createUser(SystemModels.UserRequest request) {
        PermissionGuard.require(Perms.USER_MANAGE);
        if (request.password() == null || request.password().isBlank()) {
            throw new BusinessException(400, "VALIDATION", "请设置初始密码");
        }
        PasswordPolicy.check(request.password(), configService.number("security.password.minLength", 8));
        if (userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, request.username().trim())) > 0) {
            throw new BusinessException(409, "DUPLICATE", "用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(request.username().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRealName(request.realName().trim());
        user.setEmployeeNo(blank(request.employeeNo()));
        user.setMedicalGroupId(request.medicalGroupId());
        user.setDeptName("心血管内科");
        user.setEnabled(1);
        user.setMustChangePassword(1);
        user.setFailedAttempts(0);
        user.setSessionVersion(0);
        applyPhone(user, request.phone());
        userMapper.insert(user);
        replaceRoles(user.getId(), request.roleIds());
        auditService.operation("user", "create", "user", user.getId(), user.getUsername(), true);
        user.setPasswordHash(null);
        return user;
    }

    @Transactional
    public SysUser updateUser(Long id, SystemModels.UserRequest request) {
        PermissionGuard.require(Perms.USER_MANAGE);
        SysUser user = requireUser(id);
        user.setRealName(request.realName().trim());
        user.setEmployeeNo(blank(request.employeeNo()));
        user.setMedicalGroupId(request.medicalGroupId());
        applyPhone(user, request.phone());
        userMapper.updateById(user);
        if (request.roleIds() != null) {
            replaceRoles(id, request.roleIds());
        }
        user.setPasswordHash(null);
        return user;
    }

    @Transactional
    public void setEnabled(Long id, boolean enabled) {
        PermissionGuard.require(Perms.USER_MANAGE);
        if (AuthContext.require().id().equals(id)) {
            throw new BusinessException(400, "VALIDATION", "不能停用当前登录账号");
        }
        SysUser user = requireUser(id);
        user.setEnabled(enabled ? 1 : 0);
        if (!enabled) {
            user.setSessionVersion((user.getSessionVersion() == null ? 0 : user.getSessionVersion()) + 1);
        }
        userMapper.updateById(user);
        auditService.operation("user", enabled ? "enable" : "disable", "user", id, user.getUsername(), true);
    }

    @Transactional
    public void resetPassword(Long id, String password) {
        PermissionGuard.require(Perms.USER_MANAGE);
        PasswordPolicy.check(password, configService.number("security.password.minLength", 8));
        SysUser user = requireUser(id);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(1);
        user.setFailedAttempts(0);
        user.setSessionVersion((user.getSessionVersion() == null ? 0 : user.getSessionVersion()) + 1);
        userMapper.updateById(user);
        auditService.operation("user", "reset-password", "user", id, user.getUsername(), true);
    }

    public List<SysRole> roles() {
        PermissionGuard.require(Perms.ROLE_MANAGE);
        return roleMapper.selectList(Wrappers.<SysRole>lambdaQuery().orderByAsc(SysRole::getId));
    }

    public List<SysPermission> permissions() {
        PermissionGuard.require(Perms.ROLE_MANAGE);
        return permissionMapper.selectList(Wrappers.<SysPermission>lambdaQuery().orderByAsc(SysPermission::getModule).orderByAsc(SysPermission::getCode));
    }

    public List<String> rolePermissionCodes(Long roleId) {
        PermissionGuard.require(Perms.ROLE_MANAGE);
        return jdbc.queryForList("""
                SELECT p.code FROM sys_permission p
                JOIN sys_role_permission rp ON rp.permission_id = p.id
                WHERE rp.role_id = ?
                """, String.class, roleId);
    }

    @Transactional
    public void updateRolePermissions(Long roleId, List<Long> permissionIds) {
        PermissionGuard.require(Perms.ROLE_MANAGE);
        SysRole role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException(404, "NOT_FOUND", "角色不存在");
        }
        rolePermissionMapper.delete(Wrappers.<SysRolePermission>lambdaQuery().eq(SysRolePermission::getRoleId, roleId));
        boolean grantsReview = false;
        if (permissionIds != null) {
            for (Long permissionId : permissionIds) {
                SysPermission permission = permissionMapper.selectById(permissionId);
                if (permission == null) {
                    continue;
                }
                if (Perms.APPOINTMENT_REVIEW.equals(permission.getCode())) {
                    grantsReview = true;
                }
                SysRolePermission row = new SysRolePermission();
                row.setRoleId(roleId);
                row.setPermissionId(permissionId);
                rolePermissionMapper.insert(row);
            }
        }
        auditService.operation("role", "grant", "role", roleId,
                grantsReview ? "显式授予临床审核权" : "更新角色权限", true);
    }

    public List<SysDict> dicts(String type) {
        var query = Wrappers.<SysDict>lambdaQuery().eq(SysDict::getEnabled, 1).orderByAsc(SysDict::getSortNo);
        if (type != null && !type.isBlank()) {
            query.eq(SysDict::getDictType, type);
        }
        return dictMapper.selectList(query);
    }

    @Transactional
    public SysDict saveDict(SystemModels.DictRequest request, Long id) {
        PermissionGuard.require(Perms.DICT_MANAGE);
        SysDict dict = id == null ? new SysDict() : dictMapper.selectById(id);
        if (dict == null) {
            throw new BusinessException(404, "NOT_FOUND", "字典不存在");
        }
        if (id == null) {
            dict.setDictType(request.dictType());
            dict.setDictCode(request.dictCode());
        }
        dict.setDictLabel(request.dictLabel());
        dict.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        dict.setEnabled(request.enabled() == null || request.enabled() ? 1 : 0);
        dict.setExtraJson(request.extraJson());
        if (id == null) {
            dictMapper.insert(dict);
        } else {
            dictMapper.updateById(dict);
        }
        return dict;
    }

    public List<Ward> wards() {
        return wardMapper.selectList(Wrappers.<Ward>lambdaQuery().orderByAsc(Ward::getSortNo).orderByAsc(Ward::getId));
    }

    @Transactional
    public Ward saveWard(SystemModels.WardRequest request, Long id) {
        PermissionGuard.require(Perms.BED_CONFIG);
        Ward ward = id == null ? new Ward() : requireWard(id);
        ward.setCode(request.code().trim());
        ward.setName(request.name().trim());
        ward.setBuilding(request.building());
        ward.setFloorNo(request.floorNo());
        ward.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        ward.setEnabled(request.enabled() == null || request.enabled() ? 1 : 0);
        ward.setRemark(request.remark());
        if (id == null) {
            wardMapper.insert(ward);
        } else {
            wardMapper.updateById(ward);
        }
        return ward;
    }

    public List<Room> rooms(Long wardId) {
        return roomMapper.selectList(Wrappers.<Room>lambdaQuery().eq(Room::getWardId, wardId).orderByAsc(Room::getSortNo));
    }

    @Transactional
    public Room saveRoom(Long wardId, SystemModels.RoomRequest request, Long id) {
        PermissionGuard.require(Perms.BED_CONFIG);
        requireWard(wardId);
        Room room = id == null ? new Room() : roomMapper.selectById(id);
        if (room == null) {
            throw new BusinessException(404, "NOT_FOUND", "病房不存在");
        }
        room.setWardId(wardId);
        room.setCode(request.code().trim());
        room.setName(request.name().trim());
        room.setGenderLimit(blank(request.genderLimit()));
        room.setSortNo(request.sortNo() == null ? 0 : request.sortNo());
        room.setEnabled(request.enabled() == null || request.enabled() ? 1 : 0);
        room.setRemark(request.remark());
        if (id == null) {
            roomMapper.insert(room);
        } else {
            roomMapper.updateById(room);
        }
        return room;
    }

    public List<Bed> beds(Long roomId) {
        return bedMapper.selectList(Wrappers.<Bed>lambdaQuery().eq(Bed::getRoomId, roomId).orderByAsc(Bed::getBedNo));
    }

    @Transactional
    public Bed saveBed(Long roomId, SystemModels.BedRequest request, Long id) {
        PermissionGuard.require(Perms.BED_CONFIG);
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException(404, "NOT_FOUND", "病房不存在");
        }
        Bed bed = id == null ? new Bed() : bedMapper.selectById(id);
        if (bed == null) {
            throw new BusinessException(404, "NOT_FOUND", "床位不存在");
        }
        if (id != null && !roomId.equals(bed.getRoomId())) {
            throw new BusinessException(400, "VALIDATION", "不能把床位改到其他病房，请新建床位");
        }
        bed.setRoomId(roomId);
        bed.setWardId(room.getWardId());
        bed.setBedNo(request.bedNo().trim());
        bed.setCode(request.code().trim());
        bed.setRemark(request.remark());
        if (id == null) {
            bed.setStatus("FREE");
            bed.setExpectedDischarge(0);
            bed.setEnabled(1);
            bed.setVersion(0);
            bedMapper.insert(bed);
        } else {
            bedMapper.updateById(bed);
        }
        return bed;
    }

    public List<MedicalGroup> groups() {
        PermissionGuard.require(Perms.GROUP_MANAGE);
        return groupMapper.selectList(Wrappers.<MedicalGroup>lambdaQuery().orderByAsc(MedicalGroup::getId));
    }

    @Transactional
    public MedicalGroup saveGroup(SystemModels.GroupRequest request, Long id) {
        PermissionGuard.require(Perms.GROUP_MANAGE);
        MedicalGroup group = id == null ? new MedicalGroup() : groupMapper.selectById(id);
        if (group == null) {
            throw new BusinessException(404, "NOT_FOUND", "医疗组不存在");
        }
        group.setCode(request.code().trim());
        group.setName(request.name().trim());
        group.setSpecialty(request.specialty().trim());
        group.setLeaderUserId(request.leaderUserId());
        group.setEnabled(request.enabled() == null || request.enabled() ? 1 : 0);
        group.setRemark(request.remark());
        if (id == null) {
            groupMapper.insert(group);
        } else {
            groupMapper.updateById(group);
        }
        return group;
    }

    private void replaceRoles(Long userId, List<Long> roleIds) {
        userRoleMapper.delete(Wrappers.<SysUserRole>lambdaQuery().eq(SysUserRole::getUserId, userId));
        if (roleIds == null) {
            return;
        }
        for (Long roleId : roleIds) {
            if (roleMapper.selectById(roleId) == null) {
                continue;
            }
            SysUserRole row = new SysUserRole();
            row.setUserId(userId);
            row.setRoleId(roleId);
            userRoleMapper.insert(row);
        }
    }

    private void applyPhone(SysUser user, String phone) {
        String digits = FieldCrypto.digits(phone);
        if (digits != null) {
            user.setPhoneEnc(crypto.encrypt(digits));
            user.setPhoneHash(crypto.hash(digits));
        }
    }

    private SysUser requireUser(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(404, "NOT_FOUND", "用户不存在");
        }
        return user;
    }

    private Ward requireWard(Long id) {
        Ward ward = wardMapper.selectById(id);
        if (ward == null) {
            throw new BusinessException(404, "NOT_FOUND", "病区不存在");
        }
        return ward;
    }

    private String blank(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
