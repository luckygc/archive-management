package github.luckygc.am.module.archive.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.jspecify.annotations.Nullable;

import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowBatchProjectionRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowDeleteRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowInsertRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowLookupRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowPageRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowProjectionRequest;
import github.luckygc.am.module.archive.mapper.ArchiveItemLineRowRequests.ArchiveItemLineRowUpdateRequest;

@Mapper
public interface ArchiveMapper {

    Long findParentId(@Param("id") Long id);

    int countChildCategories(@Param("categoryId") Long categoryId);

    int tableExists(@Param("tableName") String tableName);

    int columnExists(@Param("tableName") String tableName, @Param("columnName") String columnName);

    List<Map<String, Object>> listTableColumns(@Param("tableNames") List<String> tableNames);

    int indexExists(@Param("indexName") String indexName);

    int executeSql(@Param("sql") String sql);

    int updateCategoryTableStatus(
            @Param("id") Long id,
            @Param("archiveLevel") String archiveLevel,
            @Param("fieldScope") String fieldScope,
            @Param("tableName") String tableName,
            @Param("tableStatus") String tableStatus);

    List<Map<String, Object>> listItemOverview(
            @Param("fondsCode") @Nullable String fondsCode,
            @Param("page") ArchiveDynamicItemPageWindow page);

    long countItemOverview(@Param("fondsCode") @Nullable String fondsCode);

    List<Map<String, Object>> listRelatedFilterCategories(@Param("categoryId") Long categoryId);

    List<Map<String, Object>> listDynamicItems(
            @Param("source") ArchiveDynamicItemSource source,
            @Param("projection") ArchiveDynamicItemProjection projection,
            @Param("criteria") ArchiveDynamicItemCriteria criteria,
            @Param("page") ArchiveDynamicItemPageWindow page);

    int countDynamicItems(
            @Param("source") ArchiveDynamicItemSource source,
            @Param("criteria") ArchiveDynamicItemCriteria criteria);

    Map<String, Object> summarizeDynamicItems(
            @Param("source") ArchiveDynamicItemSource source,
            @Param("criteria") ArchiveDynamicItemCriteria criteria);

    @Nullable Long getMaxItemIdForSearchRebuild(@Param("tableName") String tableName);

    int countItemsForSearchRebuild(
            @Param("tableName") String tableName, @Param("maxItemId") Long maxItemId);

    List<Long> listItemIdsForSearchRebuild(
            @Param("tableName") String tableName,
            @Param("afterId") long afterId,
            @Param("maxItemId") Long maxItemId,
            @Param("limit") int limit);

    Long insertArchiveItem(
            @Param("archiveLevel") String archiveLevel,
            @Param("volumeId") Long volumeId,
            @Param("fondsCode") String fondsCode,
            @Param("fondsName") String fondsName,
            @Param("categoryCode") String categoryCode,
            @Param("categoryName") String categoryName,
            @Param("archiveNo") String archiveNo,
            @Param("securityLevelId") Long securityLevelId,
            @Param("retentionPeriodId") Long retentionPeriodId,
            @Param("archiveYear") int archiveYear);

    Long getEnabledArchiveRepositoryId(@Param("id") Long id);

    int updateArchiveItemRepository(@Param("id") Long id, @Param("repositoryId") Long repositoryId);

    int countArchiveItemsByArchiveNo(
            @Param("categoryCode") String categoryCode,
            @Param("archiveNo") String archiveNo,
            @Param("excludedId") @Nullable Long excludedId);

    int insertDynamicRecord(
            @Param("tableName") String tableName,
            @Param("columns") String columns,
            @Param("values") List<Object> values);

    int updateArchiveItem(
            @Param("id") Long id,
            @Param("volumeId") Long volumeId,
            @Param("fondsCode") String fondsCode,
            @Param("fondsName") String fondsName,
            @Param("archiveNo") String archiveNo,
            @Param("securityLevelId") Long securityLevelId,
            @Param("retentionPeriodId") Long retentionPeriodId,
            @Param("archiveYear") int archiveYear);

    int updateDynamicRecord(
            @Param("tableName") String tableName,
            @Param("id") Long id,
            @Param("assignments") List<ArchiveSqlAssignment> assignments);

    int markDynamicRecordDeleted(
            @Param("tableName") String tableName,
            @Param("id") Long id,
            @Param("deletedBy") Long deletedBy);

    Map<String, Object> loadDynamicRecord(
            @Param("tableName") String tableName, @Param("id") Long id);

    List<Map<String, Object>> loadDynamicRecords(
            @Param("tableName") String tableName, @Param("ids") List<Long> ids);

    Map<String, Object> getArchiveItem(@Param("id") Long id);

    List<Map<String, Object>> listArchiveVolumes(
            @Param("fondsCode") String fondsCode, @Param("categoryCode") String categoryCode);

    Map<String, Object> getArchiveVolume(@Param("id") Long id);

    Long insertArchiveVolume(
            @Param("fondsCode") String fondsCode,
            @Param("fondsName") String fondsName,
            @Param("categoryCode") String categoryCode,
            @Param("categoryName") String categoryName,
            @Param("archiveNo") String archiveNo,
            @Param("archiveYear") int archiveYear);

    int updateArchiveVolumeRepository(
            @Param("id") Long id, @Param("repositoryId") Long repositoryId);

    int countArchiveVolumesByArchiveNo(
            @Param("categoryCode") String categoryCode,
            @Param("archiveNo") String archiveNo,
            @Param("excludedId") @Nullable Long excludedId);

    List<Map<String, Object>> listArchiveItemElectronicFiles(
            @Param("archiveItemId") Long archiveItemId);

    Long insertArchiveItemElectronicFile(
            @Param("archiveItemId") Long archiveItemId,
            @Param("storageObjectId") Long storageObjectId,
            @Param("usageType") String usageType,
            @Param("displayOrder") int displayOrder);

    int deleteArchiveItemElectronicFile(
            @Param("archiveItemId") Long archiveItemId,
            @Param("electronicFileId") Long electronicFileId);

    Long getArchiveItemElectronicFileStorageObjectId(
            @Param("archiveItemId") Long archiveItemId,
            @Param("electronicFileId") Long electronicFileId);

    int markArchiveItemDeleted(@Param("id") Long id, @Param("deletedBy") Long deletedBy);

    int lockArchiveItem(
            @Param("id") Long id,
            @Param("lockReason") String lockReason,
            @Param("lockedBy") Long lockedBy);

    int unlockArchiveItem(@Param("id") Long id);

    int replaceSearchProjection(
            @Param("archiveItemId") Long archiveItemId,
            @Param("searchText") String searchText,
            @Param("indexVersion") int indexVersion);

    int deleteSearchProjection(@Param("archiveItemId") Long archiveItemId);

    List<Map<String, Object>> listPendingSearchOutbox(@Param("limit") int limit);

    int markSearchOutboxProcessed(@Param("id") Long id);

    int markSearchOutboxFailed(@Param("id") Long id, @Param("lastError") String lastError);

    List<Map<String, Object>> listUniqueConstraints(@Param("categoryId") Long categoryId);

    Map<String, Object> getUniqueConstraint(@Param("id") Long id);

    Long insertUniqueConstraint(
            @Param("categoryId") Long categoryId,
            @Param("archiveLevel") String archiveLevel,
            @Param("constraintCode") String constraintCode,
            @Param("constraintName") String constraintName,
            @Param("indexName") String indexName,
            @Param("enabled") boolean enabled);

    int updateUniqueConstraint(
            @Param("id") Long id,
            @Param("categoryId") Long categoryId,
            @Param("archiveLevel") String archiveLevel,
            @Param("constraintCode") String constraintCode,
            @Param("constraintName") String constraintName,
            @Param("indexName") String indexName,
            @Param("enabled") boolean enabled);

    int deleteUniqueConstraint(@Param("id") Long id, @Param("categoryId") Long categoryId);

    int deleteUniqueConstraintFields(@Param("constraintId") Long constraintId);

    int insertUniqueConstraintField(
            @Param("constraintId") Long constraintId,
            @Param("fieldId") Long fieldId,
            @Param("fieldOrder") int fieldOrder);

    List<Map<String, Object>> listUniqueConstraintFields(@Param("constraintId") Long constraintId);

    int markFieldsExactSearchable(
            @Param("categoryId") Long categoryId, @Param("fieldIds") List<Long> fieldIds);

    int moveItemToVolume(
            @Param("volumeId") Long volumeId,
            @Param("archiveItemId") Long archiveItemId,
            @Param("displayOrder") int displayOrder);

    List<Map<String, Object>> listItemRelations(
            @Param("archiveItemId") Long archiveItemId,
            @Param("criteria") ArchiveItemRelationCriteria criteria,
            @Param("page") ArchiveItemRelationCriteria.ArchiveItemRelationPageWindow page);

    Map<String, Object> getItemRelation(
            @Param("id") Long id, @Param("archiveItemId") Long archiveItemId);

    Long insertItemRelation(
            @Param("sourceItemId") Long sourceItemId, @Param("targetItemId") Long targetItemId);

    int deleteItemRelation(@Param("id") Long id, @Param("archiveItemId") Long archiveItemId);

    List<Map<String, Object>> listItemLineTables(@Param("categoryId") Long categoryId);

    Map<String, Object> getItemLineTable(@Param("id") Long id);

    int countItemLineTablesByPhysicalTableName(
            @Param("physicalTableName") String physicalTableName);

    Long insertItemLineTable(
            @Param("categoryId") Long categoryId,
            @Param("tableCode") String tableCode,
            @Param("tableName") String tableName,
            @Param("physicalTableName") String physicalTableName,
            @Param("sortOrder") int sortOrder);

    int updateItemLineTablePhysicalName(
            @Param("id") Long id, @Param("physicalTableName") String physicalTableName);

    List<Map<String, Object>> listItemLineFields(@Param("lineTableId") Long lineTableId);

    Long insertItemLineField(
            @Param("lineTableId") Long lineTableId,
            @Param("fieldCode") String fieldCode,
            @Param("fieldName") String fieldName,
            @Param("fieldType") String fieldType,
            @Param("columnName") String columnName,
            @Param("exactSearchable") boolean exactSearchable,
            @Param("sortOrder") int sortOrder);

    List<Map<String, Object>> listItemLineRows(
            @Param("request") ArchiveItemLineRowPageRequest request);

    List<Map<String, Object>> listItemLineRowsForProjection(
            @Param("request") ArchiveItemLineRowProjectionRequest request);

    List<Map<String, Object>> listItemLineRowsForProjectionBatch(
            @Param("request") ArchiveItemLineRowBatchProjectionRequest request);

    Map<String, Object> getItemLineRow(@Param("request") ArchiveItemLineRowLookupRequest request);

    Long insertItemLineRow(@Param("request") ArchiveItemLineRowInsertRequest request);

    int updateItemLineRow(@Param("request") ArchiveItemLineRowUpdateRequest request);

    int deleteItemLineRow(@Param("request") ArchiveItemLineRowDeleteRequest request);
}
