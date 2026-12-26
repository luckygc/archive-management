package github.luckygc.am.module.archive.item.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import github.luckygc.am.common.exception.BadRequestException;
import github.luckygc.am.module.archive.item.service.ArchiveItemLineTableService.ArchiveItemLineTableDto;
import github.luckygc.am.module.archive.item.service.ArchiveItemLineTableService.ArchiveItemLineTableRequest;
import github.luckygc.am.module.archive.mapper.ArchiveMapper;
import github.luckygc.am.module.archive.metadata.ArchiveDynamicTableNames;
import github.luckygc.am.module.archive.metadata.ArchiveManagementMode;
import github.luckygc.am.module.archive.metadata.ArchiveTableStatus;
import github.luckygc.am.module.archive.metadata.service.ArchiveCategoryService;
import github.luckygc.am.module.archive.metadata.service.ArchiveMetadataService;
import github.luckygc.am.module.archive.metadata.service.ArchiveMetadataTypes.ArchiveCategoryDto;
import github.luckygc.am.module.authorization.service.AuthorizationPermissionService;

@DisplayName("档案明细表服务")
class ArchiveItemLineTableServiceTests {

    private final ArchiveMapper archiveMapper = mock(ArchiveMapper.class);
    private final ArchiveCategoryService archiveCategoryService =
            mock(ArchiveCategoryService.class);
    private final ArchiveItemLineTableService service =
            new ArchiveItemLineTableService(
                    archiveMapper,
                    mock(ArchiveMetadataService.class),
                    archiveCategoryService,
                    mock(AuthorizationPermissionService.class));

    @Test
    @DisplayName("创建明细表时忽略调用方传入的物理表名并由服务端派生受管表名")
    void createLineTableShouldIgnoreCallerPhysicalTableName() {
        String expectedPhysicalName =
                ArchiveDynamicTableNames.stableIdentifier(
                        ArchiveDynamicTableNames.ITEM_LINE_TABLE_PREFIX, "contract_probe");
        when(archiveCategoryService.getCategory(7L)).thenReturn(category());
        when(archiveMapper.countItemLineTablesByPhysicalTableName(expectedPhysicalName))
                .thenReturn(0);
        when(archiveMapper.tableExists(expectedPhysicalName)).thenReturn(0);
        when(archiveMapper.insertItemLineTable(7L, "probe", "Probe", expectedPhysicalName, 1))
                .thenReturn(12L);
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable(expectedPhysicalName));
        when(archiveMapper.listItemLineFields(12L)).thenReturn(List.of());

        ArchiveItemLineTableDto result =
                service.createLineTable(
                        7L, new ArchiveItemLineTableRequest("probe", "Probe", "am_user", 1), 9L);

        assertThat(result.physicalTableName()).isEqualTo(expectedPhysicalName);
        verify(archiveMapper).insertItemLineTable(7L, "probe", "Probe", expectedPhysicalName, 1);
        verify(archiveMapper, never()).tableExists("am_user");
        verify(archiveMapper, never())
                .insertItemLineTable(anyLong(), anyString(), anyString(), eq("am_user"), anyInt());
    }

    @Test
    @DisplayName("派生物理表已在 PostgreSQL 中存在时拒绝创建明细表")
    void createLineTableShouldRejectWhenPhysicalTableAlreadyExistsInDatabase() {
        String expectedPhysicalName =
                ArchiveDynamicTableNames.stableIdentifier(
                        ArchiveDynamicTableNames.ITEM_LINE_TABLE_PREFIX, "contract_probe");
        when(archiveCategoryService.getCategory(7L)).thenReturn(category());
        when(archiveMapper.countItemLineTablesByPhysicalTableName(expectedPhysicalName))
                .thenReturn(0);
        when(archiveMapper.tableExists(expectedPhysicalName)).thenReturn(1);

        assertThatThrownBy(
                        () ->
                                service.createLineTable(
                                        7L,
                                        new ArchiveItemLineTableRequest(
                                                "probe", "Probe", "am_user", 1),
                                        9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("已存在");

        verify(archiveMapper, never())
                .insertItemLineTable(anyLong(), anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("派生物理表已被活动明细表定义占用时拒绝创建明细表")
    void createLineTableShouldRejectWhenPhysicalTableAlreadyRegistered() {
        String expectedPhysicalName =
                ArchiveDynamicTableNames.stableIdentifier(
                        ArchiveDynamicTableNames.ITEM_LINE_TABLE_PREFIX, "contract_probe");
        when(archiveCategoryService.getCategory(7L)).thenReturn(category());
        when(archiveMapper.countItemLineTablesByPhysicalTableName(expectedPhysicalName))
                .thenReturn(1);

        assertThatThrownBy(
                        () ->
                                service.createLineTable(
                                        7L,
                                        new ArchiveItemLineTableRequest("probe", "Probe", null, 1),
                                        9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("已存在");

        verify(archiveMapper, never()).tableExists(anyString());
        verify(archiveMapper, never())
                .insertItemLineTable(anyLong(), anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("非受管前缀物理表名在建表 schema 探测前失败")
    void buildLineTableShouldRejectUnmanagedPhysicalTableNameBeforeSchemaAccess() {
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable("am_user"));
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(List.of(lineField(21L, "party_name", "f_party_name", "TEXT")));

        assertThatThrownBy(() -> service.buildLineTable(12L, 9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态明细表名非法");

        verifyNoSchemaAccess();
    }

    @Test
    @DisplayName("系统明细元数据表名在建表 schema 探测前失败")
    void buildLineTableShouldRejectReservedMetadataTableNameBeforeSchemaAccess() {
        when(archiveMapper.getItemLineTable(12L))
                .thenReturn(lineTable("am_archive_item_line_table"));
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(List.of(lineField(21L, "party_name", "f_party_name", "TEXT")));

        assertThatThrownBy(() -> service.buildLineTable(12L, 9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态明细表名非法");

        verifyNoSchemaAccess();
    }

    @Test
    @DisplayName("物理表和字段列均已存在时不执行任何 DDL")
    void buildExistingTableShouldNotChangeExistingColumns() {
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable());
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(List.of(lineField(21L, "party_name", "f_party_name", "TEXT")));
        when(archiveMapper.tableExists("am_archive_item_line_contract_party")).thenReturn(1);
        when(archiveMapper.columnExists("am_archive_item_line_contract_party", "f_party_name"))
                .thenReturn(1);

        service.buildLineTable(12L, 9L);

        verify(archiveMapper, never()).executeSql(anyString());
    }

    @Test
    @DisplayName("物理表已存在时精确补充后来新增的字段列")
    void buildExistingTableShouldAddMissingColumn() {
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable());
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(List.of(lineField(22L, "amount", "f_amount", "DECIMAL")));
        when(archiveMapper.tableExists("am_archive_item_line_contract_party")).thenReturn(1);
        when(archiveMapper.columnExists("am_archive_item_line_contract_party", "f_amount"))
                .thenReturn(0);

        service.buildLineTable(12L, 9L);

        verify(archiveMapper)
                .executeSql(
                        "alter table am_archive_item_line_contract_party add column f_amount numeric");
    }

    @Test
    @DisplayName("任一字段列名包含非法字符时在 schema 探测前失败")
    void buildExistingTableShouldRejectInvalidColumnName() {
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable());
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(
                        List.of(
                                lineField(21L, "party_name", "f_party_name", "TEXT"),
                                lineField(22L, "bad", "bad-column", "TEXT")));

        assertThatThrownBy(() -> service.buildLineTable(12L, 9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("字段列名非法");

        verifyNoSchemaAccess();
    }

    @Test
    @DisplayName("超长物理表名在 schema 探测前失败")
    void buildLineTableShouldRejectOverlongPhysicalTableNameBeforeSchemaAccess() {
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable("a".repeat(64)));
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(List.of(lineField(21L, "party_name", "f_party_name", "TEXT")));

        assertThatThrownBy(() -> service.buildLineTable(12L, 9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("动态明细表名非法");

        verifyNoSchemaAccess();
    }

    @Test
    @DisplayName("超长字段列名在 schema 探测前失败")
    void buildLineTableShouldRejectOverlongColumnNameBeforeSchemaAccess() {
        when(archiveMapper.getItemLineTable(12L)).thenReturn(lineTable());
        when(archiveMapper.listItemLineFields(12L))
                .thenReturn(List.of(lineField(21L, "party_name", "a".repeat(64), "TEXT")));

        assertThatThrownBy(() -> service.buildLineTable(12L, 9L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("字段列名非法");

        verifyNoSchemaAccess();
    }

    private static Map<String, Object> lineTable() {
        return lineTable("am_archive_item_line_contract_party");
    }

    private static ArchiveCategoryDto category() {
        return new ArchiveCategoryDto(
                7L,
                null,
                "contract",
                "合同档案",
                ArchiveManagementMode.ITEM_ONLY,
                null,
                "am_archive_item_contract",
                null,
                null,
                ArchiveTableStatus.BUILT,
                null,
                true,
                1,
                null,
                null);
    }

    private static Map<String, Object> lineTable(String physicalTableName) {
        return Map.of(
                "id",
                12L,
                "categoryId",
                7L,
                "tableCode",
                "contract_party",
                "tableName",
                "合同方",
                "physicalTableName",
                physicalTableName,
                "sortOrder",
                1,
                "enabled",
                true);
    }

    private void verifyNoSchemaAccess() {
        verify(archiveMapper, never()).tableExists(anyString());
        verify(archiveMapper, never()).columnExists(anyString(), anyString());
        verify(archiveMapper, never()).executeSql(anyString());
    }

    private static Map<String, Object> lineField(
            Long id, String fieldCode, String columnName, String fieldType) {
        return Map.of(
                "id", id,
                "lineTableId", 12L,
                "fieldCode", fieldCode,
                "fieldName", fieldCode,
                "fieldType", fieldType,
                "columnName", columnName,
                "exactSearchable", false,
                "sortOrder", 1,
                "enabled", true);
    }
}
