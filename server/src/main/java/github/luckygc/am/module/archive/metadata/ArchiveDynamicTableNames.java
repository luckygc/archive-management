package github.luckygc.am.module.archive.metadata;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;

import github.luckygc.am.common.exception.BadRequestException;
import github.luckygc.am.module.archive.ArchiveLevel;
import github.luckygc.am.module.archive.metadata.service.ArchiveMetadataTypes.ArchiveCategoryDto;

/** 动态档案表命名规则。 */
public final class ArchiveDynamicTableNames {

    public static final String ITEM_LINE_TABLE_PREFIX = "am_archive_item_line_";

    private static final int POSTGRESQL_IDENTIFIER_LIMIT = 63;
    private static final int HASH_SUFFIX_LENGTH = 12;
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern NON_IDENTIFIER_CHARS = Pattern.compile("[^a-z0-9_]+");
    private static final Pattern REPEATED_UNDERSCORES = Pattern.compile("_+");
    private static final Set<String> RESERVED_ITEM_LINE_TABLE_NAMES =
            Set.of("am_archive_item_line_table", "am_archive_item_line_field");

    private ArchiveDynamicTableNames() {}

    public static void validateLineTableName(@Nullable String tableName) {
        if (StringUtils.isBlank(tableName)
                || tableName.length() > POSTGRESQL_IDENTIFIER_LIMIT
                || !tableName.startsWith(ITEM_LINE_TABLE_PREFIX)
                || tableName.length() == ITEM_LINE_TABLE_PREFIX.length()
                || RESERVED_ITEM_LINE_TABLE_NAMES.contains(tableName)
                || !IDENTIFIER_PATTERN.matcher(tableName).matches()) {
            throw new BadRequestException("动态明细表名非法");
        }
    }

    public static ArchiveLevel normalizeArchiveLevel(ArchiveLevel archiveLevel) {
        return archiveLevel == null ? ArchiveLevel.ITEM : archiveLevel;
    }

    public static boolean supportsArchiveLevel(
            ArchiveCategoryDto category, ArchiveLevel archiveLevel) {
        ArchiveLevel normalizedLevel = normalizeArchiveLevel(archiveLevel);
        return normalizedLevel != ArchiveLevel.VOLUME
                || category.managementMode() == ArchiveManagementMode.VOLUME_ITEM;
    }

    public static String tableName(ArchiveCategoryDto category, ArchiveLevel archiveLevel) {
        return tableName(category, archiveLevel, ArchiveFieldScope.METADATA);
    }

    public static String tableName(
            ArchiveCategoryDto category, ArchiveLevel archiveLevel, ArchiveFieldScope fieldScope) {
        ArchiveLevel normalizedLevel = normalizeArchiveLevel(archiveLevel);
        ArchiveFieldScope normalizedScope = normalizeFieldScope(fieldScope);
        String configuredName =
                switch (normalizedScope) {
                    case METADATA ->
                            normalizedLevel == ArchiveLevel.VOLUME
                                    ? category.volumeTableName()
                                    : category.itemTableName();
                    case PHYSICAL ->
                            normalizedLevel == ArchiveLevel.VOLUME
                                    ? category.volumePhysicalTableName()
                                    : category.itemPhysicalTableName();
                };
        if (StringUtils.isNotBlank(configuredName)) {
            return configuredName;
        }
        String objectType = normalizedLevel == ArchiveLevel.VOLUME ? "volume" : "item";
        String suffix =
                normalizedScope == ArchiveFieldScope.METADATA
                        ? "data"
                        : normalizedScope.value().toLowerCase();
        return stableIdentifier(
                "am_archive_" + objectType + "_" + suffix + "_", category.categoryCode());
    }

    public static ArchiveFieldScope normalizeFieldScope(ArchiveFieldScope fieldScope) {
        return fieldScope == null ? ArchiveFieldScope.METADATA : fieldScope;
    }

    public static String stableIdentifier(String prefix, String stableKey) {
        String normalizedPrefix = StringUtils.trimToEmpty(prefix).toLowerCase(Locale.ROOT);
        if (StringUtils.isBlank(normalizedPrefix) || !normalizedPrefix.matches("[a-z][a-z0-9_]*")) {
            throw new IllegalArgumentException("数据库对象名前缀非法：" + prefix);
        }
        String readable = readableFragment(stableKey);
        String hash =
                DigestUtils.md5Hex(StringUtils.trimToEmpty(stableKey))
                        .substring(0, HASH_SUFFIX_LENGTH);
        int readableLimit =
                POSTGRESQL_IDENTIFIER_LIMIT - normalizedPrefix.length() - 1 - HASH_SUFFIX_LENGTH;
        if (readableLimit <= 0) {
            throw new IllegalArgumentException("数据库对象名前缀过长：" + prefix);
        }
        String truncatedReadable =
                StringUtils.stripEnd(
                        readable.substring(0, Math.min(readable.length(), readableLimit)), "_");
        if (StringUtils.isBlank(truncatedReadable)) {
            truncatedReadable = "key";
        }
        return normalizedPrefix + truncatedReadable + "_" + hash;
    }

    private static String readableFragment(String stableKey) {
        String readable =
                NON_IDENTIFIER_CHARS
                        .matcher(StringUtils.trimToEmpty(stableKey).toLowerCase(Locale.ROOT))
                        .replaceAll("_");
        readable = REPEATED_UNDERSCORES.matcher(readable).replaceAll("_");
        readable = StringUtils.strip(readable, "_");
        if (StringUtils.isBlank(readable)) {
            return "key";
        }
        if (!Character.isLetter(readable.charAt(0))) {
            return "k_" + readable;
        }
        return readable;
    }
}
