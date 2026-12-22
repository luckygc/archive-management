create unique index uk_am_archive_item_line_table_physical_name_active
    on am_archive_item_line_table (physical_table_name)
    where deleted_flag = false;
