# Справочник плейсхолдеров 2.0.0

Список содержит примеры динамических параметров. Группа skils дублирует skills. Дополнительно по умолчанию доступны %custom_brand%, %animation_logo%, %condition_server_status% и %condition_ping_status%.

## bedrock

```text
%bedrock_adaptive_radius%
%bedrock_device%
%bedrock_input_mode%
%bedrock_language%
%bedrock_platform%
%bedrock_protocol%
%bedrock_render_distance%
%bedrock_requested_radius%
%bedrock_transport%
%bedrock_ui_profile%
%bedrock_version%
```

## inventory

```text
%inventory_amount_diamond%
%inventory_boots%
%inventory_chestplate%
%inventory_free_slots%
%inventory_has_diamond_sword%
%inventory_helmet%
%inventory_is_full%
%inventory_item_count%
%inventory_item_durability%
%inventory_item_in_hand%
%inventory_item_name%
%inventory_leggings%
%inventory_used_slots%
```

## math

```text
%math_2+2%
```

## mot

```text
%mot_active_entities%
%mot_label%
%mot_limit%
%mot_loaded_chunks%
%mot_mspt%
%mot_mspt_color%
%mot_network_download%
%mot_network_upload%
%mot_percent%
%mot_radius_limit%
%mot_requested_radius%
%mot_tick_p95%
%mot_tick_p99%
%mot_tps%
%mot_tps_color%
```

## player

```text
%player_armor%
%player_biome%
%player_direction%
%player_displayname%
%player_exp%
%player_exp_percent%
%player_first_join%
%player_flying%
%player_food%
%player_gamemode%
%player_health%
%player_health_bar%
%player_health_percent%
%player_is_op%
%player_last_join%
%player_level%
%player_max_health%
%player_name%
%player_on_ground%
%player_ping%
%player_ping_color%
%player_pitch%
%player_playtime%
%player_radius%
%player_saturation%
%player_sneaking%
%player_sprinting%
%player_uuid%
%player_world%
%player_x%
%player_xuid%
%player_y%
%player_yaw%
%player_z%
```

## rel

```text
%rel_player_distance%
%rel_player_name%
%rel_player_same_world%
%rel_player_self%
```

## server

```text
%server_chunks%
%server_core%
%server_cpu_usage%
%server_date%
%server_entities%
%server_free_slots%
%server_java_version%
%server_max_players%
%server_memory_free%
%server_memory_max%
%server_memory_percent%
%server_memory_used%
%server_motd%
%server_mspt%
%server_name%
%server_online%
%server_online_percent%
%server_plugins%
%server_time%
%server_tps%
%server_uptime%
%server_uptime_formatted%
%server_version%
%server_worlds%
```

## skills

```text
%skills_average_session%
%skills_best_killstreak%
%skills_best_streak%
%skills_blocks_broken%
%skills_blocks_placed%
%skills_deaths%
%skills_first_join%
%skills_first_join_date%
%skills_joins%
%skills_kd%
%skills_kdr%
%skills_kills%
%skills_killstreak%
%skills_last_join%
%skills_last_join_date%
%skills_last_seen%
%skills_last_seen_date%
%skills_longest_session%
%skills_longest_session_ms%
%skills_mob_kills%
%skills_name%
%skills_online%
%skills_play_ms%
%skills_playtime%
%skills_playtime_clock%
%skills_playtime_days%
%skills_playtime_formatted%
%skills_playtime_hms%
%skills_playtime_hours%
%skills_playtime_minutes%
%skills_playtime_seconds%
%skills_playtime_short%
%skills_pvp_deaths%
%skills_session%
%skills_session_clock%
%skills_session_days%
%skills_session_formatted%
%skills_session_hms%
%skills_session_hours%
%skills_session_minutes%
%skills_session_seconds%
%skills_session_short%
%skills_streak%
%skills_total_kills%
```

## skils

```text
%skils_average_session%
%skils_best_killstreak%
%skils_best_streak%
%skils_blocks_broken%
%skils_blocks_placed%
%skils_deaths%
%skils_first_join%
%skils_first_join_date%
%skils_joins%
%skils_kd%
%skils_kdr%
%skils_kills%
%skils_killstreak%
%skils_last_join%
%skils_last_join_date%
%skils_last_seen%
%skils_last_seen_date%
%skils_longest_session%
%skils_longest_session_ms%
%skils_mob_kills%
%skils_name%
%skils_online%
%skils_play_ms%
%skils_playtime%
%skils_playtime_clock%
%skils_playtime_days%
%skils_playtime_formatted%
%skils_playtime_hms%
%skils_playtime_hours%
%skils_playtime_minutes%
%skils_playtime_seconds%
%skils_playtime_short%
%skils_pvp_deaths%
%skils_session%
%skils_session_clock%
%skils_session_days%
%skils_session_formatted%
%skils_session_hms%
%skils_session_hours%
%skils_session_minutes%
%skils_session_seconds%
%skils_session_short%
%skils_streak%
%skils_total_kills%
```

## world

```text
%world_chunks%
%world_difficulty%
%world_entities%
%world_is_day%
%world_is_night%
%world_is_raining%
%world_name%
%world_online%
%world_spawn_x%
%world_spawn_y%
%world_spawn_z%
%world_time%
%world_time_formatted%
%world_weather%
```

Время сервера и календарные даты зависят от часового пояса JVM. Память показана в МиБ, задержка и длительность тика в мс. CPU показывает нагрузку процесса в процентах при доступности данных JVM. Режим игры и UI profile возвращаются числами. Данные устройства и ввода сообщаются клиентом. Не используйте их для принятия решений о правах. Без Xbox XUID может быть пустым. Для inventory_amount_ и inventory_has_ подставьте ID предмета, например minecraft:emerald. Предметы считаются в основном инвентаре.
