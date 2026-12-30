package com.platform.system.dict.service;

import com.platform.system.UpdateByIdSql;
import com.platform.system.dict.dto.DictAdminDto;
import com.platform.system.dict.entity.DictEntity;
import com.platform.system.dict.entity.DictItemEntity;
import com.platform.system.dict.mapper.DictItemMapper;
import com.platform.system.dict.mapper.DictMapper;
import com.platform.system.dict.mapper.DictUsageMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** An emptied optional field ({@code ""} / empty map) is stored as NULL; an absent one is kept. An outdated {@code updateTime} is refused. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DictAdminServiceClearFieldsTest {

    @Mock DictMapper dictMapper;
    @Mock DictItemMapper itemMapper;
    @Mock DictUsageMapper usageMapper;
    @Mock DictQueryService queryService;

    private DictAdminService service;
    private final DictEntity type = new DictEntity();
    private final DictItemEntity item = new DictItemEntity();

    @BeforeEach
    void setUp() {
        service = new DictAdminService(dictMapper, itemMapper, usageMapper,
                new DictJsonCodec(JsonMapper.builder().build()), queryService);
        type.setId("t1");
        type.setMark(1);
        type.setDictCode("gender");
        type.setNameI18n("{\"en\":\"Gender\"}");
        type.setRemark("note");
        item.setId("i1");
        item.setMark(1);
        item.setDictCode("gender");
        item.setLabelI18n("{\"en\":\"Male\"}");
        item.setCssClass("outline");
        when(dictMapper.selectById("t1")).thenReturn(type);
        when(itemMapper.selectById("i1")).thenReturn(item);
        when(dictMapper.updateById(any(DictEntity.class))).thenReturn(1);
        when(itemMapper.updateById(any(DictItemEntity.class))).thenReturn(1);
    }

    @Test
    void updateType_clearsRemarkAndName() {
        service.updateType("t1", new DictAdminDto.TypeUpdateRequest(Map.of(), "", null));

        assertThat(type.getRemark()).isNull();
        assertThat(type.getNameI18n()).isNull();
        verify(dictMapper).updateById(type);
        assertThat(UpdateByIdSql.of(DictMapper.class, type)).contains("remark=?").contains("name_i18n=?");
    }

    @Test
    void updateType_keepsAbsentFields() {
        service.updateType("t1", new DictAdminDto.TypeUpdateRequest(null, null, null));

        assertThat(type.getRemark()).isEqualTo("note");
        assertThat(type.getNameI18n()).contains("Gender");
    }

    @Test
    void updateItem_clearsColourAndLabel_andRefreshesReaders() {
        service.updateItem("i1", new DictAdminDto.ItemUpdateRequest(Map.of(), null, "", null, null));

        assertThat(item.getCssClass()).isNull();
        assertThat(item.getLabelI18n()).isNull();
        verify(itemMapper).updateById(item);
        assertThat(UpdateByIdSql.of(DictItemMapper.class, item)).contains("css_class=?").contains("label_i18n=?");
        verify(queryService).evict("gender");
    }

    @Test
    void updateItem_keepsAbsentFields() {
        service.updateItem("i1", new DictAdminDto.ItemUpdateRequest(null, 5, null, null, null));

        assertThat(item.getCssClass()).isEqualTo("outline");
        assertThat(item.getLabelI18n()).contains("Male");
    }

    // ─── the version the form was loaded with ───────────────────────────

    private static final OffsetDateTime STORED = OffsetDateTime.parse("2026-01-01T00:00:00.123456Z");

    @Test
    void anOutdatedForm_isRefused_andNothingWritten() {
        type.setUpdateTime(STORED);
        item.setUpdateTime(STORED);
        OffsetDateTime outdated = STORED.minusSeconds(1);

        assertThatThrownBy(() -> service.updateType("t1", new DictAdminDto.TypeUpdateRequest(null, "x", outdated)))
                .hasMessage("error.common.concurrentEdit");
        assertThatThrownBy(() -> service.updateItem("i1", new DictAdminDto.ItemUpdateRequest(null, 5, null, null, outdated)))
                .hasMessage("error.common.concurrentEdit");

        verify(dictMapper, never()).updateById(any(DictEntity.class));
        verify(itemMapper, never()).updateById(any(DictItemEntity.class));
        verifyNoInteractions(queryService);
    }

    @Test
    void theLoadedVersion_orNone_isSaved() {
        type.setUpdateTime(STORED);
        item.setUpdateTime(STORED);
        when(dictMapper.selectList(any())).thenReturn(List.of(type));
        when(itemMapper.selectList(any())).thenReturn(List.of(item));
        assertThat(service.listTypes()).extracting(DictAdminDto.TypeView::updateTime).containsExactly(STORED);
        assertThat(service.listItems("gender")).extracting(DictAdminDto.ItemView::updateTime).containsExactly(STORED);

        for (OffsetDateTime loaded : new OffsetDateTime[] {STORED, null}) {
            service.updateType("t1", new DictAdminDto.TypeUpdateRequest(null, "x", loaded));
            service.updateItem("i1", new DictAdminDto.ItemUpdateRequest(null, 5, null, null, loaded));
        }

        verify(dictMapper, times(2)).updateById(type);
        verify(itemMapper, times(2)).updateById(item);
    }
}
