alter table am_archive_item_line_table
    add constraint ck_am_archive_item_line_table_physical_name_prefix
        check (
            physical_table_name is null
                or (
                    physical_table_name like 'am\_archive\_item\_line\_%' escape '\'
                    and char_length(physical_table_name) <= 63
                    and physical_table_name ~ '^am_archive_item_line_[a-z0-9_]+$'
                )
        );

create unique index uk_am_archive_item_line_table_physical_name_active
    on am_archive_item_line_table (physical_table_name)
    where deleted_flag = false;
