package github.luckygc.am.module.archive.item.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import github.luckygc.am.common.exception.BadRequestException;
import github.luckygc.am.module.archive.ArchiveLevel;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowBatchProjectionRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowProjectionRequest;
import github.luckygc.am.module.archive.mapper.ArchiveMapper;
import github.luckygc.am.module.archive.metadata.ArchiveFieldControl;
import github.luckygc.am.module.archive.metadata.ArchiveFieldScope;
import github.luckygc.am.module.archive.metadata.ArchiveFieldType;
import github.luckygc.am.module.archive.metadata.ArchiveManagementMode;
import github.luckygc.am.module.archive.metadata.ArchiveTableStatus;
import github.luckygc.am.module.archive.metadata.service.ArchiveCategoryService;
import github.luckygc.am.module.archive.metadata.service.ArchiveMetadataService;
import github.luckygc.am.module.archive.metadata.service.ArchiveMetadataTypes.ArchiveCategoryDto;
import github.luckygc.am.module.archive.metadata.service.ArchiveMetadataTypes.ArchiveFieldDto;

@DisplayName("搜索投影明细标识符白名单")
class ArchiveItemSearchProjectionLineIdentifierTests {

    private final ArchiveMapper archiveMapper = mock(ArchiveMapper.class);
    private final ArchiveMetadataService metadataService = mock(ArchiveMetadataService.class);
    private final ArchiveCategoryService categoryService = mock(ArchiveCategoryService.class);
    private final ArchiveItemSearchProjectionSynchronizer service =
            new ArchiveItemSearchProjectionSynchronizer(
                    metadataService, categoryService, archiveMapper);

    @BeforeEach
    void setUp() {
        when(archiveMapper.getArchiveItem(3L)).thenReturn(Map.of("categoryCode", "contract"));
        when(categoryService.listCategories(null)).thenReturn(List.of(category()));
        when(archiveMapper.tableExists("am_archive_item_contract")).thenReturn(1);
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM)).thenReturn(List.of());
        when(archiveMapper.loadDynamicRecord("am_archive_item_contract", 3L))
                .thenReturn(Map.of("id", 3L));
    }

    @Test
    @DisplayName("非法明细物理表名不得进入 schema 探测或动态 SQL")
    void shouldRejectInvalidLineTableIdentifierBeforeMapperUse() {
        when(archiveMapper.listItemLineTables(7L)).thenReturn(List.of(lineTable("bad-table")));

        assertThatThrownBy(() -> service.synchronize(3L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态明细表名非法");

        verify(archiveMapper, never()).tableExists("bad-table");
        verify(archiveMapper, never())
                .listItemLineRowsForProjection(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("非受管前缀明细物理表名不得进入 schema 探测或动态 SQL")
    void shouldRejectUnmanagedLineTablePrefixBeforeMapperUse() {
        when(archiveMapper.listItemLineTables(7L)).thenReturn(List.of(lineTable("am_user")));

        assertThatThrownBy(() -> service.synchronize(3L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态明细表名非法");

        verify(archiveMapper, never()).tableExists("am_user");
        verify(archiveMapper, never())
                .listItemLineRowsForProjection(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("超长明细列名不得进入动态投影 SQL")
    void shouldRejectOverlongLineColumnBeforeDynamicSql() {
        when(archiveMapper.listItemLineTables(7L))
                .thenReturn(List.of(lineTable("am_archive_item_line_contract")));
        when(archiveMapper.tableExists("am_archive_item_line_contract")).thenReturn(1);
        when(archiveMapper.listItemLineFields(4L)).thenReturn(List.of(lineField("a".repeat(64))));

        assertThatThrownBy(() -> service.synchronize(3L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("字段列名非法");

        verify(archiveMapper, never())
                .listItemLineRowsForProjection(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("搜索投影跳过启用字段列尚未物化的明细表")
    void shouldSkipLineTableWithUnmaterializedColumn() {
        when(archiveMapper.listItemLineTables(7L))
                .thenReturn(List.of(lineTable("am_archive_item_line_contract")));
        when(archiveMapper.tableExists("am_archive_item_line_contract")).thenReturn(1);
        when(archiveMapper.listItemLineFields(4L)).thenReturn(List.of(lineField("f_party_name")));
        when(archiveMapper.columnExists("am_archive_item_line_contract", "f_party_name"))
                .thenReturn(0);

        service.synchronize(3L);

        verify(archiveMapper, never())
                .listItemLineRowsForProjection(org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("搜索投影允许启用的动态字段为空")
    void shouldAllowNullDynamicFieldValue() {
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM))
                .thenReturn(List.of(textField()));

        service.synchronize(3L);

        verify(archiveMapper).deleteSearchProjection(3L);
    }

    @Test
    @DisplayName("批量同步在条目列表为空时直接返回不查库")
    void batchShouldReturnEarlyWhenItemIdsEmpty() {
        service.synchronizeBatch(7L, List.of());

        verifyNoInteractions(categoryService, metadataService, archiveMapper);
    }

    @Test
    @DisplayName("批量同步按批只加载一次分类、字段、catalog 和动态明细数据")
    void batchShouldMinimizeMetadataAndCatalogQueries() {
        when(categoryService.getCategory(7L)).thenReturn(category());
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM))
                .thenReturn(List.of(textField()));
        when(archiveMapper.listItemLineTables(7L))
                .thenReturn(List.of(lineTable(4L, "am_archive_item_line_contract")));
        when(archiveMapper.listItemLineFields(4L))
                .thenReturn(List.of(lineField("f_party_name", "相对方")));
        when(archiveMapper.listTableColumns(
                        List.of("am_archive_item_contract", "am_archive_item_line_contract")))
                .thenReturn(
                        List.of(
                                tableColumn("am_archive_item_contract", "id"),
                                tableColumn("am_archive_item_contract", "f_title"),
                                tableColumn("am_archive_item_line_contract", "f_party_name")));
        when(archiveMapper.loadDynamicRecords("am_archive_item_contract", List.of(1L, 2L, 3L)))
                .thenReturn(
                        List.of(
                                Map.of("id", 1L, "f_title", "合同甲"),
                                Map.of("id", 2L, "f_title", "合同乙"),
                                Map.of("id", 3L, "f_title", "合同丙")));
        when(archiveMapper.listItemLineRowsForProjectionBatch(
                        new ArchiveItemLineRowBatchProjectionRequest(
                                "am_archive_item_line_contract",
                                List.of(1L, 2L, 3L),
                                List.of("f_party_name"))))
                .thenReturn(
                        List.of(
                                Map.of("id", 10L, "item_id", 1L, "f_party_name", "甲方"),
                                Map.of("id", 11L, "item_id", 3L, "f_party_name", "丙方")));

        service.synchronizeBatch(7L, List.of(1L, 2L, 3L));

        verify(categoryService, times(1)).getCategory(7L);
        verify(categoryService, never()).listCategories(any());
        verify(metadataService, times(1)).listEnabledFields(7L, ArchiveLevel.ITEM);
        verify(archiveMapper, times(1)).listItemLineTables(7L);
        verify(archiveMapper, times(1)).listItemLineFields(4L);
        verify(archiveMapper, times(1))
                .listTableColumns(
                        List.of("am_archive_item_contract", "am_archive_item_line_contract"));
        verify(archiveMapper, times(1))
                .loadDynamicRecords("am_archive_item_contract", List.of(1L, 2L, 3L));
        verify(archiveMapper, times(1))
                .listItemLineRowsForProjectionBatch(
                        new ArchiveItemLineRowBatchProjectionRequest(
                                "am_archive_item_line_contract",
                                List.of(1L, 2L, 3L),
                                List.of("f_party_name")));
        verify(archiveMapper, never()).getArchiveItem(anyLong());
        verify(archiveMapper, never()).tableExists(anyString());
        verify(archiveMapper, never()).columnExists(anyString(), anyString());
        verify(archiveMapper, never()).loadDynamicRecord(anyString(), anyLong());
        verify(archiveMapper, never()).listItemLineRowsForProjection(any());

        verify(archiveMapper).replaceSearchProjection(1L, "题名 合同甲\n相对方 甲方", 1);
        verify(archiveMapper).replaceSearchProjection(2L, "题名 合同乙", 1);
        verify(archiveMapper).replaceSearchProjection(3L, "题名 合同丙\n相对方 丙方", 1);
    }

    @Test
    @DisplayName("批量同步在读取字段前拒绝非受管明细表和系统保留表")
    void batchShouldRejectUnmanagedAndReservedLineTablesBeforeFieldLookup() {
        when(categoryService.getCategory(7L)).thenReturn(category());
        for (String name :
                List.of("am_user", "am_archive_item_line_table", "am_archive_item_line_field")) {
            when(archiveMapper.listItemLineTables(7L)).thenReturn(List.of(lineTable(name)));

            assertThatThrownBy(() -> service.synchronizeBatch(7L, List.of(1L)))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("动态明细表名非法");
        }

        verify(archiveMapper, never()).listItemLineFields(anyLong());
        verify(archiveMapper, never()).listTableColumns(anyList());
        verify(archiveMapper, never()).listItemLineRowsForProjectionBatch(any());
    }

    @Test
    @DisplayName("批量同步在非法主表名、明细表名或明细列名时不触发 schema 探测或动态 SQL")
    void batchShouldRejectInvalidIdentifiersBeforeCatalogOrDynamicSql() {
        when(categoryService.getCategory(7L)).thenReturn(category("bad-main-table"));
        assertThatThrownBy(() -> service.synchronizeBatch(7L, List.of(1L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态主表名非法");

        when(categoryService.getCategory(7L)).thenReturn(category());
        when(archiveMapper.listItemLineTables(7L)).thenReturn(List.of(lineTable("bad-table")));
        assertThatThrownBy(() -> service.synchronizeBatch(7L, List.of(1L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态明细表名非法");

        when(archiveMapper.listItemLineTables(7L))
                .thenReturn(List.of(lineTable("am_archive_item_line_contract")));
        when(archiveMapper.listItemLineFields(4L)).thenReturn(List.of(lineField("a".repeat(64))));
        assertThatThrownBy(() -> service.synchronizeBatch(7L, List.of(1L)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("字段列名非法");

        verify(archiveMapper, never()).listTableColumns(anyList());
        verify(archiveMapper, never()).loadDynamicRecords(anyString(), anyList());
        verify(archiveMapper, never()).listItemLineRowsForProjectionBatch(any());
    }

    @Test
    @DisplayName("批量同步在主动态表缺失时删除整批投影且不查询动态记录")
    void batchShouldDeleteAllProjectionsWhenMainTableMissing() {
        when(categoryService.getCategory(7L)).thenReturn(category());
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM))
                .thenReturn(List.of(textField()));
        when(archiveMapper.listItemLineTables(7L)).thenReturn(List.of());
        when(archiveMapper.listTableColumns(List.of("am_archive_item_contract")))
                .thenReturn(List.of());

        service.synchronizeBatch(7L, List.of(1L, 2L));

        verify(archiveMapper).deleteSearchProjection(1L);
        verify(archiveMapper).deleteSearchProjection(2L);
        verify(archiveMapper, never()).loadDynamicRecords(anyString(), anyList());
        verify(archiveMapper, never()).listItemLineRowsForProjectionBatch(any());
    }

    @Test
    @DisplayName("批量同步跳过缺失表、无字段表和存在未物化列的明细表")
    void batchShouldSkipMissingEmptyAndUnmaterializedLineTables() {
        when(categoryService.getCategory(7L)).thenReturn(category());
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM))
                .thenReturn(List.of(textField()));
        when(archiveMapper.listItemLineTables(7L))
                .thenReturn(
                        List.of(
                                lineTable(4L, "am_archive_item_line_missing"),
                                lineTable(5L, "am_archive_item_line_empty"),
                                lineTable(6L, "am_archive_item_line_partial"),
                                lineTable(8L, "am_archive_item_line_ready")));
        when(archiveMapper.listItemLineFields(4L))
                .thenReturn(List.of(lineField("f_missing_col", "缺失列")));
        when(archiveMapper.listItemLineFields(5L)).thenReturn(List.of());
        when(archiveMapper.listItemLineFields(6L))
                .thenReturn(List.of(lineField("f_exists", "已物化"), lineField("f_pending", "未物化")));
        when(archiveMapper.listItemLineFields(8L))
                .thenReturn(List.of(lineField("f_ready", "可用明细")));
        when(archiveMapper.listTableColumns(
                        List.of(
                                "am_archive_item_contract",
                                "am_archive_item_line_missing",
                                "am_archive_item_line_empty",
                                "am_archive_item_line_partial",
                                "am_archive_item_line_ready")))
                .thenReturn(
                        List.of(
                                tableColumn("am_archive_item_contract", "id"),
                                tableColumn("am_archive_item_line_empty", "id"),
                                tableColumn("am_archive_item_line_partial", "f_exists"),
                                tableColumn("am_archive_item_line_ready", "f_ready")));
        when(archiveMapper.loadDynamicRecords("am_archive_item_contract", List.of(1L)))
                .thenReturn(List.of(Map.of("id", 1L, "f_title", "合同甲")));
        when(archiveMapper.listItemLineRowsForProjectionBatch(
                        new ArchiveItemLineRowBatchProjectionRequest(
                                "am_archive_item_line_ready", List.of(1L), List.of("f_ready"))))
                .thenReturn(List.of(Map.of("id", 90L, "item_id", 1L, "f_ready", "明细值")));

        service.synchronizeBatch(7L, List.of(1L));

        verify(archiveMapper, times(1)).listItemLineRowsForProjectionBatch(any());
        verify(archiveMapper).replaceSearchProjection(1L, "题名 合同甲\n可用明细 明细值", 1);
    }

    @Test
    @DisplayName("批量同步会删除已删除条目和空文本条目的投影")
    void batchShouldDeleteMissingAndBlankTextItems() {
        when(categoryService.getCategory(7L)).thenReturn(category());
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM))
                .thenReturn(List.of(textField()));
        when(archiveMapper.listItemLineTables(7L)).thenReturn(List.of());
        when(archiveMapper.listTableColumns(List.of("am_archive_item_contract")))
                .thenReturn(List.of(tableColumn("am_archive_item_contract", "id")));
        Map<String, Object> blankRecord = new LinkedHashMap<>();
        blankRecord.put("id", 2L);
        blankRecord.put("f_title", "   ");
        when(archiveMapper.loadDynamicRecords("am_archive_item_contract", List.of(1L, 2L, 3L)))
                .thenReturn(List.of(Map.of("id", 1L, "f_title", "有效合同"), blankRecord));

        service.synchronizeBatch(7L, List.of(1L, 2L, 3L));

        verify(archiveMapper).replaceSearchProjection(1L, "题名 有效合同", 1);
        verify(archiveMapper).deleteSearchProjection(2L);
        verify(archiveMapper).deleteSearchProjection(3L);
    }

    @Test
    @DisplayName("批量同步生成的搜索投影文本与单条同步完全一致")
    void batchProjectionTextShouldMatchSingleItemSynchronize() {
        List<ArchiveFieldDto> fields = List.of(textField(), dateField(), dateTimeField());
        Map<String, Object> dynamicRecord = new LinkedHashMap<>();
        dynamicRecord.put("id", 3L);
        dynamicRecord.put("f_title", "年度采购合同");
        dynamicRecord.put("f_sign_date", Date.valueOf(LocalDate.of(2026, 7, 15)));
        dynamicRecord.put(
                "f_signed_at", Timestamp.valueOf(LocalDateTime.of(2026, 7, 15, 14, 30, 5)));

        List<Map<String, Object>> lineTables =
                List.of(
                        lineTable(4L, "am_archive_item_line_party"),
                        lineTable(5L, "am_archive_item_line_clause"));
        List<Map<String, Object>> partyFields =
                List.of(lineField("f_party_name", "相对方"), lineField("f_role", "角色"));
        List<Map<String, Object>> clauseFields = List.of(lineField("f_clause_no", "条款号"));
        List<Map<String, Object>> partyRows =
                List.of(
                        Map.of("id", 101L, "item_id", 3L, "f_party_name", "甲公司", "f_role", "采购方"),
                        Map.of("id", 102L, "item_id", 3L, "f_party_name", "乙公司", "f_role", "供应方"));
        List<Map<String, Object>> clauseRows =
                List.of(Map.of("id", 201L, "item_id", 3L, "f_clause_no", "第3条"));

        when(categoryService.getCategory(7L)).thenReturn(category());
        when(metadataService.listEnabledFields(7L, ArchiveLevel.ITEM)).thenReturn(fields);
        when(archiveMapper.loadDynamicRecord("am_archive_item_contract", 3L))
                .thenReturn(dynamicRecord);
        when(archiveMapper.loadDynamicRecords("am_archive_item_contract", List.of(3L)))
                .thenReturn(List.of(dynamicRecord));
        when(archiveMapper.listItemLineTables(7L)).thenReturn(lineTables);
        when(archiveMapper.listItemLineFields(4L)).thenReturn(partyFields);
        when(archiveMapper.listItemLineFields(5L)).thenReturn(clauseFields);
        when(archiveMapper.tableExists("am_archive_item_line_party")).thenReturn(1);
        when(archiveMapper.tableExists("am_archive_item_line_clause")).thenReturn(1);
        when(archiveMapper.columnExists("am_archive_item_line_party", "f_party_name"))
                .thenReturn(1);
        when(archiveMapper.columnExists("am_archive_item_line_party", "f_role")).thenReturn(1);
        when(archiveMapper.columnExists("am_archive_item_line_clause", "f_clause_no"))
                .thenReturn(1);
        when(archiveMapper.listTableColumns(
                        List.of(
                                "am_archive_item_contract",
                                "am_archive_item_line_party",
                                "am_archive_item_line_clause")))
                .thenReturn(
                        List.of(
                                tableColumn("am_archive_item_contract", "id"),
                                tableColumn("am_archive_item_line_party", "f_party_name"),
                                tableColumn("am_archive_item_line_party", "f_role"),
                                tableColumn("am_archive_item_line_clause", "f_clause_no")));
        when(archiveMapper.listItemLineRowsForProjection(
                        new ArchiveItemLineRowProjectionRequest(
                                "am_archive_item_line_party",
                                3L,
                                List.of("f_party_name", "f_role"))))
                .thenReturn(partyRows);
        when(archiveMapper.listItemLineRowsForProjection(
                        new ArchiveItemLineRowProjectionRequest(
                                "am_archive_item_line_clause", 3L, List.of("f_clause_no"))))
                .thenReturn(clauseRows);
        when(archiveMapper.listItemLineRowsForProjectionBatch(
                        new ArchiveItemLineRowBatchProjectionRequest(
                                "am_archive_item_line_party",
                                List.of(3L),
                                List.of("f_party_name", "f_role"))))
                .thenReturn(partyRows);
        when(archiveMapper.listItemLineRowsForProjectionBatch(
                        new ArchiveItemLineRowBatchProjectionRequest(
                                "am_archive_item_line_clause",
                                List.of(3L),
                                List.of("f_clause_no"))))
                .thenReturn(clauseRows);

        service.synchronize(3L);
        service.synchronizeBatch(7L, List.of(3L));

        ArgumentCaptor<String> textCaptor = ArgumentCaptor.forClass(String.class);
        verify(archiveMapper, times(2))
                .replaceSearchProjection(
                        org.mockito.ArgumentMatchers.eq(3L),
                        textCaptor.capture(),
                        org.mockito.ArgumentMatchers.eq(1));
        assertThat(textCaptor.getAllValues().get(1)).isEqualTo(textCaptor.getAllValues().get(0));
    }

    private static Map<String, Object> lineTable(String physicalTableName) {
        return lineTable(4L, physicalTableName);
    }

    private static Map<String, Object> lineTable(Long id, String physicalTableName) {
        return Map.of("id", id, "physicalTableName", physicalTableName);
    }

    private static Map<String, Object> lineField(String columnName) {
        return lineField(columnName, "字段");
    }

    private static Map<String, Object> lineField(String columnName, String fieldName) {
        return Map.of("columnName", columnName, "fieldName", fieldName);
    }

    private static Map<String, Object> tableColumn(String tableName, String columnName) {
        return Map.of("table_name", tableName, "column_name", columnName);
    }

    private static ArchiveFieldDto textField() {
        return field(9L, "title", "题名", ArchiveFieldType.TEXT, "f_title");
    }

    private static ArchiveFieldDto dateField() {
        return field(10L, "signDate", "签署日期", ArchiveFieldType.DATE, "f_sign_date");
    }

    private static ArchiveFieldDto dateTimeField() {
        return field(11L, "signedAt", "签署时间", ArchiveFieldType.DATETIME, "f_signed_at");
    }

    private static ArchiveFieldDto field(
            Long id,
            String fieldCode,
            String fieldName,
            ArchiveFieldType fieldType,
            String columnName) {
        return new ArchiveFieldDto(
                id,
                7L,
                ArchiveLevel.ITEM,
                ArchiveFieldScope.METADATA,
                fieldCode,
                fieldName,
                fieldType,
                columnName,
                200,
                null,
                null,
                ArchiveFieldControl.INPUT,
                true,
                null,
                0,
                true,
                1,
                0,
                true,
                1,
                0,
                true,
                false,
                true,
                0,
                null,
                null,
                null);
    }

    private static ArchiveCategoryDto category() {
        return category("am_archive_item_contract");
    }

    private static ArchiveCategoryDto category(String itemTableName) {
        LocalDateTime now = LocalDateTime.of(2026, 7, 15, 9, 0);
        return new ArchiveCategoryDto(
                7L,
                null,
                "contract",
                "合同档案",
                ArchiveManagementMode.ITEM_ONLY,
                null,
                itemTableName,
                null,
                null,
                ArchiveTableStatus.BUILT,
                now,
                true,
                1,
                now,
                now);
    }
}
