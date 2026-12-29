# 数据范围演练 —— `business-demo`


`business-demo` 模块演示 access-matrix 的 5 种 **数据范围**实际效果：同一张表、同一条 SQL，不同身份登录看到的行数不同。

范围的默认值在角色上（`role.data_scope`）；把角色分配给某个用户时可以单独改（`user_role.data_scope`，空 = 沿用角色默认）。范围按**权限**分别计算：判断“能删哪些行”时，只看带有删除权限的角色。

## 一键启动

```bash
# 后端（dev profile 会同时跑 LocalAdminSeeder + DemoSeeder）
cd backend
mvn -DskipTests install
mvn -pl core-bootstrap spring-boot:run -Dspring-boot.run.profiles=dev

# 前端
cd frontend
npm run dev
```

后端首次启动后会自动种好：
- 1 个新部门 `KYOTO`（TOKYO 的子部门）
- 5 个 demo 用户（密码统一 `demo123`）
- 5 个 demo 角色（各对应一种 `data_scope`）
- 15 条 `demo_task` 数据，跨 HQ / TOKYO / OSAKA / KYOTO 4 个部门

## 部门树

```
本社 (HQ)
 ├── 東京支社 (TOKYO)
 │    └── 京都支社 (KYOTO)    ← V10 新加，用于演示 DEPT_AND_SUB
 └── 大阪支社 (OSAKA)
```

## 5 种 Scope vs 5 个 demo 用户

| ログイン ID（登录 ID） | ユーザー名（表示名） | 密码 | 所属部门 | 角色 | `data_scope` | 视角说明 |
|--------|--------|------|---------|------|:------------:|---------|
| `tanaka_taro`        | 田中 太郎 | `demo123` | 本社     | 取締役       | **1 ALL**          | 看到所有部门所有人的 task |
| `yamada_hanako`      | 山田 花子 | `demo123` | 東京支社 | 東京支社長   | **2 DEPT_AND_SUB** | 本部门 + 所有子部门（東京 + 京都） |
| `sato_ken`           | 佐藤 健   | `demo123` | 大阪支社 | 大阪支社課長 | **3 DEPT**         | 仅本部门（大阪） |
| `suzuki_misaki`      | 鈴木 美咲 | `demo123` | 東京支社 | 一般社員     | **4 SELF**         | 只看自己创建的 task |
| `takahashi_shinichi` | 高橋 慎一 | `demo123` | 本社     | 京都連絡担当 | **5 CUSTOM**       | role_dept 表显式绑了 京都，所以只看 京都 的 |

> 顺便：`admin` / `admin` 仍是超级管理员（SUPER_ADMIN，`*:*`），会看到全部 15 条。

## 预期可见行数

| 登录身份 | 可见 task 条数 | 说明 |
|---------|:---:|---|
| `admin` (SUPER_ADMIN) | 15 | 内置超管角色的范围是 ALL |
| `tanaka_taro`        | 15 | ALL scope 等同放行 |
| `yamada_hanako`      | 8  | 東京 5 条 + 京都 3 条 |
| `sato_ken`           | 4  | 大阪 4 条 |
| `suzuki_misaki`      | 3  | 自己（東京 用户）创建的 2 条 + 在 京都 创建的 1 条 |
| `takahashi_shinichi` | 3  | 京都 3 条（CUSTOM 绑定的部门） |

> SELF 是按"我创建的"过滤，跟所属部门无关 —— `suzuki_misaki` 在 東京，但他在 京都 创的一条也能看到。

## 验证步骤

打开两个无痕浏览器窗口，分别登录两个 demo 用户：

1. 用 `tanaka_taro`（取締役）登录 → 看到 15 条
2. 用 `sato_ken`（大阪支社課長）登录 → 看到 4 条（全是 大阪）
3. 试着用 `sato_ken` 创建一条 本社 的 task → **行能写进去**（写不走 scope 过滤），但回到列表 **看不到自己刚建的那条**（因为它落到 本社，大阪 用户的 DEPT scope 排除了）。这是预期行为，体现"可写、不可见"

## 关键代码路径

- 切面定义：`core-infrastructure/.../security/rbac/DataScopeAspect.java`
- 实际改写 SQL：`core-infrastructure/.../security/rbac/DataScopeHelper.java`
- 决策构造：`core-system/.../rbac/service/DataScopeQueryService.java`（每个角色产出一条“权限集 + 范围”，见 `DataScopeGrants`；同一权限来自多个角色时取并集，任一 ALL 即全可见）
- **demo 使用范式**（业务方照抄这一段）：

```java
// business-demo/.../task/service/TaskService.java
// 传本端点 @RequiresPermission 的同一个权限码
DataScopeDecision decision = dataScopeResolver.decisionFor(DemoPermissions.TASK_READ);
LambdaQueryWrapper<TaskEntity> w = new LambdaQueryWrapper<TaskEntity>()
        .eq(TaskEntity::getMark, 1)
        .orderByDesc(TaskEntity::getCreateTime);
DataScopeHelper.apply(w, decision, TaskEntity::getDeptId, TaskEntity::getCreateUser);
Page<TaskEntity> result = taskMapper.selectPage(p, w);
```

`@DataScope` 注解只是**门禁**：service 忘了调 `apply` 时，请求会以 `INTERNAL_ERROR` 被拒绝，所有环境都一样（prod 也不放行，否则就是把整个租户的数据给出去）。

- **单对象端点也必须受约束**（`get/update/delete by id`）：`apply` 只过滤**列表**；按 id 取行用的 `selectById` 只受租户拦截器约束、**不**受数据范围约束。若不另行校验，DEPT/SELF 用户可猜 id 越部门读/改/删（IDOR）。范式见 `TaskService.loadVisibleOr404`：`selectById` 后用 `DataScopeHelper.isVisible(decision, deptId, createUser)` 判定，读不到即抛 `NOT_FOUND`（而非 `FORBIDDEN`，避免泄露 id 是否存在）；读得到、但超出当前操作的范围则抛 `FORBIDDEN`（`error.dataScope.outOfScope`）。详见 backend/AGENTS.md Hard Rule 14。

## 复位

清空 demo 数据：

```sql
DELETE FROM demo_task WHERE id LIKE 'DEMOTASK%';
DELETE FROM core_rbac_user_role_dept WHERE user_id LIKE '00000000000000000000USER1%';
DELETE FROM core_rbac_user_role WHERE user_id LIKE '00000000000000000000USER1%';
DELETE FROM core_auth_user WHERE id LIKE '00000000000000000000USER1%';
```

下次启动 DemoSeeder 会重建。
