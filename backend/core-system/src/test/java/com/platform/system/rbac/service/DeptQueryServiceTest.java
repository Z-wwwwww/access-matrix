package com.platform.system.rbac.service;

import com.platform.system.rbac.dto.DeptNode;
import com.platform.system.rbac.entity.DeptEntity;
import com.platform.system.rbac.mapper.DeptMapper;
import org.apache.ibatis.annotations.Select;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * Two views of the same tree: the admin page sees disabled departments (or they could
 * never be enabled again), every picker sees enabled ones only.
 */
@ExtendWith(MockitoExtension.class)
class DeptQueryServiceTest {

    @Mock DeptMapper deptMapper;
    @InjectMocks DeptQueryService service;

    private static final OffsetDateTime SAVED = OffsetDateTime.parse("2026-01-01T00:00:00Z");

    private static DeptEntity dept(String id, String parentId, int status) {
        DeptEntity d = new DeptEntity();
        d.setId(id);
        d.setParentId(parentId);
        d.setCode(id);
        d.setStatus(status);
        d.setUpdateTime(SAVED);
        return d;
    }

    @Test
    void adminTree_keepsADisabledDeptAtItsPlace_withItsChildrenBelowIt() {
        when(deptMapper.findAllForTenantAnyStatus("t1")).thenReturn(List.of(
                dept("root", null, 1), dept("off", "root", 0), dept("child", "off", 1)));

        List<DeptNode> roots = service.loadTreeAnyStatus("t1");

        assertThat(roots).extracting(DeptNode::getId).containsExactly("root");
        DeptNode off = roots.getFirst().getChildren().getFirst();
        assertThat(off.getId()).isEqualTo("off");
        assertThat(off.getStatus()).isZero();
        assertThat(off.getUpdateTime()).isEqualTo(SAVED);   // the edit form sends it back
        assertThat(off.getChildren()).extracting(DeptNode::getId).containsExactly("child");
    }

    @Test
    void onlyThePickerQueryFiltersOnStatus() throws Exception {
        assertThat(sqlOf("findAllForTenant")).contains("status = 1");
        assertThat(sqlOf("findAllForTenantAnyStatus")).doesNotContain("status")
                .contains("mark = 1").contains("tenant_id = #{tenantId}");
    }

    private static String sqlOf(String method) throws NoSuchMethodException {
        return DeptMapper.class.getMethod(method, String.class).getAnnotation(Select.class).value()[0];
    }
}
