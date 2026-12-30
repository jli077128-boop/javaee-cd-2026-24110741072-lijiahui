package com.kmu.cs.service.impl;

import com.kmu.cs.entity.SysUser;
import com.kmu.cs.util.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import static com.kmu.cs.service.impl.FakeDaos.user;
import static org.junit.jupiter.api.Assertions.*;

/**
 * UserServiceImpl 单元测试：构造器注入假 UserDao，不连数据库。
 * 登录锁定计数是全类共享的静态 LoginGuard，所以每个用例使用不同账号名，互不影响。
 */
class UserServiceImplTest {

    private FakeDaos.Users users;
    private UserServiceImpl svc;

    @BeforeEach
    void setUp() {
        users = new FakeDaos.Users();
        svc = new UserServiceImpl(users);
    }

    private SysUser withPassword(long id, String username, String pwd, int status) {
        SysUser u = user(id, "USER", username, status);
        u.setUsername(username);
        u.setPassword(BCrypt.hashpw(pwd, BCrypt.gensalt(4)));
        users.add(u);
        return u;
    }

    private String msg(Runnable r) {
        return assertThrows(BizException.class, r::run).getMessage();
    }

    @Test
    void loginSuccessAndDisabledAccount() {
        withPassword(1, "ut_login_ok", "123456", 1);
        withPassword(2, "ut_login_off", "123456", 0);
        assertEquals(1L, svc.login(" ut_login_ok", "123456").getId());
        assertEquals("账号已被禁用，请联系管理员", msg(() -> svc.login("ut_login_off", "123456")));
        assertEquals("请输入账号和密码", msg(() -> svc.login(" ", "x")));
    }

    @Test
    void wrongPasswordWarnsThenLocks() {
        withPassword(3, "ut_lock", "123456", 1);
        assertEquals("账号或密码错误", msg(() -> svc.login("ut_lock", "bad")));
        assertEquals("账号或密码错误", msg(() -> svc.login("ut_lock", "bad")));
        assertTrue(msg(() -> svc.login("ut_lock", "bad")).startsWith("账号或密码错误（再错 2 次"));
        assertTrue(msg(() -> svc.login("ut_lock", "bad")).startsWith("账号或密码错误（再错 1 次"));
        assertTrue(msg(() -> svc.login("ut_lock", "bad")).startsWith("密码错误次数过多"));
        assertTrue(msg(() -> svc.login("ut_lock", "123456")).startsWith("密码错误次数过多"), "锁定期间正确密码也拒绝");
        svc.resetPassword(3L);
        assertEquals(3L, svc.login("ut_lock", "123456").getId(), "管理员重置密码同时解除锁定");
    }

    @Test
    void unknownUserFailsLikeWrongPassword() {
        assertEquals("账号或密码错误", msg(() -> svc.login("ut_nobody", "123456")));
    }

    @Test
    void registerValidatesAndHashesPassword() {
        assertEquals("账号需为 4-20 位字母、数字或下划线", msg(() -> svc.register("ab", "123456", null, null)));
        assertEquals("密码至少 6 位", msg(() -> svc.register("ut_reg", "123", null, null)));
        SysUser u = svc.register("ut_reg", "abcdef", " 小明 ", "13800000000");
        assertEquals("小明", u.getNickname());
        assertEquals("USER", u.getRole());
        assertTrue(BCrypt.checkpw("abcdef", u.getPassword()));
        assertNotEquals("abcdef", u.getPassword());
        assertEquals("该账号已被注册", msg(() -> svc.register("ut_reg", "abcdef", null, null)));
        assertEquals("ut_reg2", svc.register("ut_reg2", "abcdef", null, null).getNickname());
    }

    @Test
    void adminAddChecksRoleAndDuplicate() {
        assertEquals("账号需为 3-20 位字母、数字或下划线", msg(() -> svc.add("a", null, "USER", null, null)));
        assertEquals("角色不正确", msg(() -> svc.add("ut_add", null, "BOSS", null, null)));
        svc.add("ut_add", null, "AGENT", null, "a@b.c");
        SysUser u = users.findByUsername("ut_add");
        assertEquals("AGENT", u.getRole());
        assertTrue(BCrypt.checkpw("123456", u.getPassword()));
        assertEquals("账号已存在", msg(() -> svc.add("ut_add", null, "USER", null, null)));
        assertEquals(1, svc.list(null, null).size());
    }

    @Test
    void toggleStatusCannotDisableSelf() {
        withPassword(5, "ut_toggle", "123456", 1);
        assertEquals("不能禁用自己", msg(() -> svc.toggleStatus(5L, 5L)));
        assertEquals("用户不存在", msg(() -> svc.toggleStatus(404L, 1L)));
        svc.toggleStatus(5L, 99L);
        assertEquals(0, svc.findById(5L).getStatus());
        svc.toggleStatus(5L, 99L);
        assertEquals(1, svc.findById(5L).getStatus());
    }

    @Test
    void resetPasswordAndOnline() {
        withPassword(6, "ut_reset", "oldpwd", 1);
        assertEquals("用户不存在", msg(() -> svc.resetPassword(404L)));
        svc.resetPassword(6L);
        assertTrue(BCrypt.checkpw("123456", users.findById(6L).getPassword()));
        svc.setOnline(6L, true);
        assertEquals(1, users.findById(6L).getOnline());
    }
}
