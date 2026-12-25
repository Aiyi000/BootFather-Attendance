package com.bootfather.module.attendance.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.bootfather.core.auth.model.AuthSubject;
import com.bootfather.core.auth.satoken.AuthContextHelper;
import com.bootfather.core.auth.seam.IdentityDirectorySeam;
import com.bootfather.core.framework.api.StandardErrorCode;
import com.bootfather.core.framework.exception.BootFatherException;
import com.bootfather.module.attendance.domain.EmployeeEntity;
import com.bootfather.module.attendance.domain.User;
import com.bootfather.module.attendance.mapper.EmployeeMapper;
import com.bootfather.module.attendance.mapper.IamProvisioningMapper;
import com.bootfather.module.attendance.mapper.UserMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/**
 * 钉钉免登（小程序/H5 微应用内，阶段 2d 平移原 DingTalkAuthService）。
 *
 * <p>链路：前端 dd.getAuthCode 拿 code → 后端应用 token 调
 * POST /topapi/v2/user/getuserinfo 换 userid+unionid → 按 bf_att_employee.dingtalk_userid
 * 匹配员工档案 → 关联 IAM 账号（无账号首次登录自动建普通员工 STAFF_MEMBER 并关联）→
 * Sa-Token 会话（平台 token 机制，Authorization: Bearer）。unionid 首次登录回填档案，
 * 作为免登与扫码两条链路的交汇锚点。被停用账号/停用员工档案一律拒绝，
 * 不借自动建号绕过停用。</p>
 *
 * <p>与平台 social-sso 的边界见 AttendanceDingTalkProperties 类注释：
 * 平台 SSO 无小程序免登、不自动建号，故考勤自带；绑定只落 bf_att_employee，
 * 不写平台 bf_social_binding。mock 模式 code="mock:&lt;userid&gt;" 或 mockUserid 参数。</p>
 */
@Service
public class DingTalkAuthService {

    private final DingTalkClient client;
    private final EmployeeMapper employeeMapper;
    private final UserMapper userMapper;
    private final IamProvisioningMapper provisioning;
    private final org.springframework.beans.factory.ObjectProvider<IdentityDirectorySeam> identityDirectory;

    public DingTalkAuthService(DingTalkClient client, EmployeeMapper employeeMapper,
                               UserMapper userMapper, IamProvisioningMapper provisioning,
                               org.springframework.beans.factory.ObjectProvider<IdentityDirectorySeam> identityDirectory) {
        this.client = client;
        this.employeeMapper = employeeMapper;
        this.userMapper = userMapper;
        this.provisioning = provisioning;
        this.identityDirectory = identityDirectory;
    }

    /** 免登身份（getuserinfo 返回字段）。 */
    public record DingTalkIdentity(String userid, String unionid, String name) {
    }

    /** 免登 code 换身份：POST /topapi/v2/user/getuserinfo。 */
    public DingTalkIdentity getIdentityByCode(String code) {
        JsonNode node = client.postJson("/topapi/v2/user/getuserinfo",
                client.appAccessToken(), Map.of("code", code));
        if (node == null || node.path("errcode").asInt(-1) != 0) {
            throw unauthorized("钉钉免登校验失败（"
                    + (node == null ? "无响应" : node.path("errmsg").asString("授权码无效或已过期"))
                    + "），请重新打开小程序");
        }
        JsonNode result = node.path("result");
        String userid = result.path("userid").asString("");
        if (userid.isBlank()) {
            throw unauthorized("钉钉免登校验失败：未取到用户标识");
        }
        return new DingTalkIdentity(userid, result.path("unionid").asString(null),
                result.path("name").asString(null));
    }

    /**
     * 按钉钉 userid 查 unionid：POST /topapi/v2/user/get（需 qyapi_get_member）。
     * 审批钩子建待办时档案无 unionid 就现查现补；mock 直接返回 mock-union-{userid}。
     */
    public String getUnionidByUserid(String userid) {
        if (userid == null || userid.isBlank()) {
            return null;
        }
        if (client.isMockMode()) {
            return "mock-union-" + userid;
        }
        JsonNode node = client.postJson("/topapi/v2/user/get",
                client.appAccessToken(), Map.of("userid", userid));
        if (node == null || node.path("errcode").asInt(-1) != 0) {
            return null;
        }
        String unionid = node.path("result").path("unionid").asString("");
        return unionid.isBlank() ? null : unionid;
    }

    /** 免登登录：code → 员工 → 账号 → 会话，返回 {token, user}。 */
    @Transactional
    public Map<String, Object> loginByCode(String code, String mockUserid) {
        String userid;
        String unionid;
        if (client.isMockMode()) {
            userid = resolveMockUserid(code, mockUserid);
            unionid = "mock-union-" + userid;
        } else {
            if (code == null || code.isBlank()) {
                throw unauthorized("缺少钉钉授权码");
            }
            DingTalkIdentity identity = getIdentityByCode(code);
            userid = identity.userid();
            unionid = identity.unionid();
        }
        EmployeeEntity employee = employeeMapper.findByUserid(userid)
                .orElseThrow(() -> unauthorized("该钉钉账号尚未绑定员工档案，请联系管理员"));
        return loginByEmployee(employee, unionid);
    }

    /** 钉钉身份 → 本系统登录（免登与 OAuth2 扫码共用）。 */
    @Transactional
    public Map<String, Object> loginByUserid(String userid, String unionid) {
        EmployeeEntity employee = employeeMapper.findByUserid(userid)
                .orElseThrow(() -> unauthorized("该钉钉账号尚未绑定员工档案，请联系管理员"));
        return loginByEmployee(employee, unionid);
    }

    private Map<String, Object> loginByEmployee(EmployeeEntity employee, String unionid) {
        if ("DISABLED".equals(employee.getStatus())) {
            throw unauthorized("该员工档案已被停用，请联系管理员");
        }
        if (unionid != null && (employee.getDingtalkUnionid() == null
                || employee.getDingtalkUnionid().isBlank())) {
            employee.setDingtalkUnionid(unionid);
            Db.save(employeeMapper, employee);
        }
        User user = userMapper.findByEmployeeId(employee.getId())
                .orElseGet(() -> createEmployeeAccount(employee));
        if (!user.isEnabled()) {
            throw unauthorized("该账号已被停用");
        }
        // 平台会话口径：login 后必须 bindSubject 主体快照（角色/权限/数据范围），
        // 否则后续请求 requireSubject 拿不到主体。主体由 IAM 的 IdentityDirectorySeam 组装，
        // 与平台密码登录/社交 SSO 同一路径。
        IdentityDirectorySeam directory = identityDirectory.getIfAvailable();
        AuthSubject subject = directory == null ? null
                : directory.loadSubjectByUserId(user.getId()).orElse(null);
        if (subject == null) {
            throw unauthorized("账号主体加载失败，请联系管理员");
        }
        StpUtil.login(user.getId(), "DINGTALK");
        AuthContextHelper.bindSubject(subject);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", StpUtil.getTokenValue());
        result.put("user", publicUser(user, employee));
        return result;
    }

    /**
     * 首次登录自动建号：员工档案存在但未关联账号时，建普通员工（STAFF_MEMBER）账号并关联。
     * 用户名优先钉钉 userid（占用时 emp-{员工id}，再撞加随机后缀）；密码随机哈希，
     * 不支持账号密码登录（需要时管理员在 IAM 重置）。停用账号能被 findByEmployeeId
     * 找到并在上层拒绝，不会走到这里绕过停用。
     */
    private User createEmployeeAccount(EmployeeEntity employee) {
        String username = employee.getDingtalkUserid();
        if (username == null || username.isBlank() || provisioning.countUsername(username) > 0) {
            username = "emp-" + employee.getId();
        }
        if (provisioning.countUsername(username) > 0) {
            username = username + "-" + UUID.randomUUID().toString().substring(0, 8);
        }
        long userId = IdWorker.getId();
        String passwordHash = com.bootfather.core.auth.crypto.SmCryptoToolkit
                .hashPassword(UUID.randomUUID().toString());
        provisioning.insertUser(userId, username, passwordHash, employee.getName(), employee.getDeptId());
        Long roleId = provisioning.findRoleIdByCode("STAFF_MEMBER");
        if (roleId != null) {
            provisioning.insertUserRole(IdWorker.getId(), userId, roleId);
        }
        provisioning.linkEmployeeAccount(employee.getId(), userId);
        employee.setIamUserId(userId);
        return userMapper.selectById(userId);
    }

    /** mock 解析 userid：mockUserid 参数优先，其次 code="mock:<userid>"，再其次 code 本身是员工 userid。 */
    private String resolveMockUserid(String code, String mockUserid) {
        if (mockUserid != null && !mockUserid.isBlank()) {
            return mockUserid;
        }
        if (code != null && code.startsWith("mock:")) {
            return code.substring("mock:".length());
        }
        if (code != null && !code.isBlank() && employeeMapper.findByUserid(code).isPresent()) {
            return code;
        }
        throw unauthorized("演示模式：请用 mock:<钉钉userid> 作为 code，或传 mockUserid 参数");
    }

    private Map<String, Object> publicUser(User user, EmployeeEntity employee) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("username", user.getUsername());
        m.put("displayName", user.getDisplayName());
        m.put("role", user.getRole() == null ? null : user.getRole().name());
        m.put("department", user.getDepartment());
        m.put("departmentId", user.getDepartmentId());
        m.put("employeeId", employee.getId());
        return m;
    }

    static BootFatherException unauthorized(String message) {
        return new BootFatherException(StandardErrorCode.AUTH_UNAUTHORIZED, message);
    }
}
