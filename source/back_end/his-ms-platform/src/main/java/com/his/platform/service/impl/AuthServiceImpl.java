package com.his.platform.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.his.common.exception.BusinessException;
import com.his.platform.dto.ChangePasswordDTO;
import com.his.platform.dto.LoginRequestDTO;
import com.his.platform.dto.SwitchPostDTO;
import com.his.common.entity.CurrentUser;
import com.his.platform.entity.SysUser;
import com.his.platform.mapper.SysUserMapper;
import com.his.platform.service.AuthService;
import com.his.platform.service.EmployeePostService;
import com.his.platform.service.SysLoginLogService;
import com.his.platform.service.SysUserService;
import com.his.platform.config.LoginHabitExecutorConfig;
import com.his.platform.support.PasswordCipherService;
import com.his.spi.service.DeptScopeService;
import com.his.common.util.JwtUtils;
import com.his.common.utils.UserUtils;
import com.his.platform.vo.*;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements AuthService {

    private final SysUserService sysUserService;

    private final EmployeePostService employeePostService;

    private final SysLoginLogService sysLoginLogService;

    private final PasswordCipherService passwordCipherService;

    private final JwtUtils jwtUtils;

    private final AuthenticationManager authenticationManager;

    private final SysUserMapper sysUserMapper;

    private final DeptScopeService deptScopeService;

    @Resource(name = LoginHabitExecutorConfig.BEAN_NAME)
    private ThreadPoolTaskExecutor loginHabitExecutor;

    @Override
    public LoginVO login(LoginRequestDTO loginRequestDTO, HttpServletRequest request) {
        String username = loginRequestDTO.getUsername();
        String cipherPassword = loginRequestDTO.getPassword();
        String password;
        try {
            password = passwordCipherService.decrypt(cipherPassword);
        } catch (RuntimeException e) {
            sysLoginLogService.record(username, request, false, "口令密文非法：" + e.getMessage());
            throw e;
        }

        CurrentUser currentUser;
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password)
            );
            currentUser = (CurrentUser) authentication.getPrincipal();
        } catch (AuthenticationException e) {
            sysLoginLogService.record(username, request, false, "认证失败：" + e.getMessage());
            throw e;
        }

        String currentRole = determineCurrentRole(currentUser, loginRequestDTO.getRoleCode());

        // 账号存在但没角色/没岗位，同样算登录失败
        if (currentRole == null) {
            String msg = (loginRequestDTO.getRoleCode() == null || loginRequestDTO.getRoleCode().isEmpty())
                    ? "当前用户未能分配任何角色，请联系管理员分配角色"
                    : "您没有该角色权限，请使用其他角色进行登录";
            sysLoginLogService.record(username, currentUser.getUserId(), currentUser.getRealName(), request, false, msg);
            throw new BusinessException(msg);
        }

        recordLoginHabit(currentUser, clientIp(request));

        Long landingDeptId = currentUser.getDeptId();
        String landingDeptName = currentUser.getDeptName();
        if (currentUser.getEmployeeId() != null) {
            EmployeePostVO post = employeePostService.resolvePrimaryPost(currentUser.getEmployeeId(), currentRole);
            if (post == null) {
                String msg = "该角色尚未分配任何科室岗位，请联系管理员在员工档案中配置";
                sysLoginLogService.record(username, currentUser.getUserId(), currentUser.getRealName(), request, false, msg);
                throw new BusinessException(msg);
            }
            landingDeptId = post.getDeptId();
            landingDeptName = post.getDeptName();
        }

        // token 同时携带当前角色与当前科室：科室随会话走，见 JwtUtils#generateToken
        String token = jwtUtils.generateToken(currentUser.getUserId(), currentUser.getUsername(), currentRole,
                landingDeptId, landingDeptName);

        LoginVO vo = new LoginVO();
        vo.setToken(token);
        vo.setUserId(currentUser.getUserId());
        vo.setEmployeeId(currentUser.getEmployeeId());
        vo.setUsername(currentUser.getUsername());
        vo.setRealName(currentUser.getRealName());
        vo.setCurrentRole(currentRole);
        vo.setPatientId(currentUser.getPatientId());
        vo.setUserType(currentUser.getUserType());

        sysLoginLogService.record(username, currentUser.getUserId(), currentUser.getRealName(), request, true,
                "登录成功（角色 " + currentRole + "，" + landingDeptName + "）");
        return vo;
    }

    @Override
    public UserLoginVO currentUserInfo() {
        CurrentUser currentUser = requireLogin();

        UserLoginVO vo = new UserLoginVO();
        vo.setUserId(currentUser.getUserId());
        vo.setEmployeeId(currentUser.getEmployeeId());
        vo.setUsername(currentUser.getUsername());
        vo.setRealName(currentUser.getRealName());
        vo.setDeptId(currentUser.getDeptId());
        vo.setDeptName(currentUser.getDeptName());
        vo.setRoles(currentUser.getRoles());
        vo.setRoleNames(sysUserService.selectRoleNames(currentUser.getRoles()));
        vo.setPermissions(currentUser.getPermissions());
        vo.setCurrentRole(currentUser.getCurrentRole());
        // 科室岗位（data_scope≠全部）在前端要落「科室口径」的默认视图，院级岗位落全院口径
        try {
            vo.setDataScoped(deptScopeService.isScoped());
        } catch (BusinessException e) {
            // 患者身份等取不到数据范围时按全院口径渲染，不把「/auth/info」整条打挂
            vo.setDataScoped(false);
        }
        return vo;
    }

    @Override
    public UserRolesVO currentUserRoles() {
        CurrentUser currentUser = requireLogin();

        UserRolesVO vo = new UserRolesVO();
        vo.setCurrentRole(currentUser.getCurrentRole());
        vo.setRoles(currentUser.getRoles());
        return vo;
    }

    @Override
    public List<EmployeePostVO> currentUserPosts() {
        CurrentUser currentUser = UserUtils.getCurrentUser();
        if (Objects.isNull(currentUser)) {
            return Collections.emptyList();
        }
        return employeePostService.listActivePosts(currentUser.getEmployeeId());
    }

    @Override
    public SwitchPostVO switchPost(SwitchPostDTO switchPostDTO) {
        return employeePostService.switchPost(requireLogin(), switchPostDTO.getRoleCode(), switchPostDTO.getDeptId());
    }

    @Override
    public PublicKeyVO publicKey() {
        PublicKeyVO vo = new PublicKeyVO();
        vo.setKeyId(passwordCipherService.getKeyId());
        vo.setPublicKey(passwordCipherService.getPublicKeyHex());
        return vo;
    }

    @Override
    public void updatePassword(ChangePasswordDTO changePasswordDTO) {
        CurrentUser currentUser = requireLogin();
        Long userId = currentUser.getUserId();
        String oldPassword = passwordCipherService.decrypt(changePasswordDTO.getOldPassword());
        String newPassword = passwordCipherService.decrypt(changePasswordDTO.getNewPassword());
        boolean success = sysUserService.changePassword(userId, oldPassword, newPassword);
        if (!success) {
            throw new BusinessException("旧密码错误");
        }

        LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(SysUser::getId, userId)
                .set(SysUser::getPasswordUpdateTime, LocalDateTime.now());
        sysUserMapper.update(null, updateWrapper);
    }

    @Override
    public void logout(HttpServletRequest request) {
        CurrentUser currentUser = UserUtils.getCurrentUser();
        if (currentUser != null) {
            sysLoginLogService.record(currentUser.getUsername(), currentUser.getUserId(), currentUser.getRealName(),
                    request, true, "退出登录");
        }
    }

    /**
     * 记录登录痕迹：最后登录时间、登录 IP、登录次数。
     *
     * <p>异步执行，登录不等这一次写库。次数用 SQL 自增而不是「读出来 +1 写回」，
     * 并发登录时不会互相覆盖计数；任何异常只落一条 WARN，不影响已经成功的登录。
     */
    private void recordLoginHabit(CurrentUser currentUser, String clientIp) {
        Long userId = currentUser.getUserId();
        String ip = clientIp;
        loginHabitExecutor.execute(() -> {
            try {
                LambdaUpdateWrapper<SysUser> updateWrapper = new LambdaUpdateWrapper<>();
                updateWrapper.eq(SysUser::getId, userId)
                        .set(SysUser::getLastLoginTime, LocalDateTime.now())
                        .set(SysUser::getLastLoginIp, ip)
                        .setSql("login_count = IFNULL(login_count, 0) + 1");
                sysUserMapper.update(updateWrapper);
            } catch (RuntimeException e) {
                log.warn("登录痕迹写入失败（登录已成功，忽略）：userId={} {}", userId, e.getMessage());
            }
        });
    }

    private CurrentUser requireLogin() {
        CurrentUser currentUser = UserUtils.getCurrentUser();
        if (currentUser == null) {
            throw new BusinessException(401, "未登录");
        }
        return currentUser;
    }

    /**
     * 获取客户端真实IP地址
     */
    private String clientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多个代理时取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.substring(0, ip.indexOf(",")).trim();
        }
        return ip;
    }

    /**
     * 确定当前角色
     *
     * @param currentUser 登录用户
     * @param roleCode    选择的角色编码（空字符串 = 登录页选「其他」，即不指定角色）
     * @return 当前角色编码，null 表示所选角色不在该用户角色列表内（多角色账号选错）
     */
    private String determineCurrentRole(CurrentUser currentUser, String roleCode) {
        List<String> roles = currentUser.getRoles();
        if (roles == null || roles.isEmpty()) {
            return null;
        }

        // 单角色账号：角色选择无意义——登录页只有少数常用角色卡片，
        // 选错卡片不应把用户挡在门外，直接使用其唯一角色。
        if (roles.size() == 1) {
            return roles.get(0);
        }

        // 多角色账号：未指定角色（选「其他」）时取其角色列表中的第一个
        // （roles 已按角色维护顺序排序，见 SysUserMapper#selectRolesByEmployeeId）
        if (roleCode == null || roleCode.isEmpty()) {
            return roles.get(0);
        }

        // 多角色账号必须选自己拥有的角色
        return roles.contains(roleCode) ? roleCode : null;
    }
}
