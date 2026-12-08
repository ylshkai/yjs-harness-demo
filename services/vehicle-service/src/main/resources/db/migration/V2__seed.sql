INSERT INTO vehicle (vin, machine_code, model, sale_status, service_status, terminal_code,
                     terminal_bind_status, online_status, version, updated_at)
VALUES ('VIN-DEMO-0001', 'MC-0001', '轻卡 4.5T', 'SOLD', 'HAS_OPENED', NULL, 'UNBOUND', 1, 0, CURRENT_TIMESTAMP),
       ('VIN-DEMO-0002', 'MC-0002', '冷藏车 6.8T', 'UNSOLD', 'NOT_OPEN', NULL, 'UNBOUND', 0, 0, CURRENT_TIMESTAMP),
       ('VIN-DEMO-0003', 'MC-0003', '牵引车 49T', 'SOLD', 'HAS_OPENED', 'T-1003', 'BOUND', 1, 1, CURRENT_TIMESTAMP),
       ('VIN-DEMO-0004', 'MC-0004', '自卸车 31T', 'SOLD', 'SUSPENDED', NULL, 'UNBOUND', 0, 0, CURRENT_TIMESTAMP);

INSERT INTO vehicle_terminal_log (vin, terminal_code, opt_type, description, opt_time, idempotency_key)
VALUES ('VIN-DEMO-0003', 'T-1003', 1, '初始绑定（种子数据）', CURRENT_TIMESTAMP, 'seed-VIN-DEMO-0003');
