CREATE TEMPORARY TABLE permission_catalog
(
    module VARCHAR(20) NOT NULL,
    action VARCHAR(10) NOT NULL
) ON COMMIT DROP;

INSERT INTO permission_catalog (module, action)
VALUES ('USERS', 'READ'),
       ('USERS', 'CREATE'),
       ('USERS', 'UPDATE'),
       ('USER_STATUS', 'UPDATE'),
       ('ROLES', 'READ'),
       ('ROLES', 'CREATE'),
       ('ROLES', 'UPDATE'),
       ('ROLES', 'DELETE'),
       ('PERMISSIONS', 'READ'),
       ('DMS', 'READ'),
       ('DMS', 'CREATE'),
       ('DMS', 'UPDATE'),
       ('RISS', 'READ'),
       ('RISS', 'CREATE'),
       ('RISS', 'UPDATE'),
       ('COMMUNITIES', 'READ'),
       ('COMMUNITIES', 'CREATE'),
       ('COMMUNITIES', 'UPDATE'),
       ('FACILITY_TYPES', 'READ'),
       ('FACILITY_TYPES', 'CREATE'),
       ('FACILITY_TYPES', 'UPDATE'),
       ('HEALTH_FACILITIES', 'READ'),
       ('HEALTH_FACILITIES', 'CREATE'),
       ('HEALTH_FACILITIES', 'UPDATE'),
       ('FACILITY_IMAGES', 'CREATE'),
       ('FACILITY_IMAGES', 'DELETE'),
       ('BUILDING_ELEMENTS', 'READ'),
       ('BUILDING_ELEMENTS', 'CREATE'),
       ('BUILDING_ELEMENTS', 'UPDATE'),
       ('BUILDING_MATERIALS', 'READ'),
       ('BUILDING_MATERIALS', 'CREATE'),
       ('BUILDING_MATERIALS', 'UPDATE'),
       ('PLAN_TYPES', 'READ'),
       ('PLAN_TYPES', 'CREATE'),
       ('PLAN_TYPES', 'UPDATE'),
       ('FACILITY_ELEMENTS', 'READ'),
       ('FACILITY_ELEMENTS', 'CREATE'),
       ('FACILITY_ELEMENTS', 'UPDATE'),
       ('FACILITY_ELEMENTS', 'DELETE'),
       ('PLANS', 'READ'),
       ('PLANS', 'CREATE'),
       ('PLANS', 'UPDATE'),
       ('PLANS', 'DELETE'),
       ('REQUESTS', 'READ'),
       ('REQUESTS', 'CREATE'),
       ('REQUESTS', 'UPDATE'),
       ('REQUESTS', 'DELETE'),
       ('REQUEST_STATUS', 'UPDATE'),
       ('REQUEST_ELEMENTS', 'READ'),
       ('REQUEST_ELEMENTS', 'CREATE'),
       ('REQUEST_ELEMENTS', 'UPDATE'),
       ('REQUEST_ELEMENTS', 'DELETE'),
       ('REQUEST_ATTACHMENTS', 'READ'),
       ('REQUEST_ATTACHMENTS', 'CREATE'),
       ('REQUEST_ATTACHMENTS', 'DELETE'),
       ('REQUEST_COMMENTS', 'READ'),
       ('REQUEST_COMMENTS', 'CREATE'),
       ('REQUEST_COMMENTS', 'UPDATE'),
       ('REQUEST_COMMENTS', 'DELETE');

INSERT INTO permission (module, action, created_at, updated_at)
SELECT module, action, now(), now()
FROM permission_catalog
ON CONFLICT (module, action) DO NOTHING;

INSERT INTO role (name, description, created_at, updated_at)
VALUES ('Admin', 'Administrador del sistema', now(), now())
ON CONFLICT (name) DO NOTHING;

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM role r
         CROSS JOIN permission p
         JOIN permission_catalog c ON c.module = p.module AND c.action = p.action
WHERE r.name = 'Admin'
ON CONFLICT (role_id, permission_id) DO NOTHING;
