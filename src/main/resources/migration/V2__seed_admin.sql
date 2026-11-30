INSERT INTO app_user (id, email, phone_number, first_name, middle_name, last_name, is_active, is_superuser_user,
                      password, is_first_login, failed_login_count, created_at, created_by)
SELECT nextval('app_user_sequence'),
       'bipeenjoshi7@gmail.com',
       '0000000000',
       'System',
       NULL,
       'Administrator',
       false,
       TRUE,
       '$2b$10$/6kYMmfcBTikLiCwLFKluOIo3YeXSH46Wqe4yhbXLpyyYAavFzaDK',
       TRUE,
       0,
       NOW(),
       'system'
WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE email = 'admin@finora.com');

INSERT INTO app_user_roles (app_user_id, roles_id)
SELECT u.id, r.id
FROM app_user u
         JOIN roles r ON r.name = 'ADMIN'
WHERE u.email = 'admin@finora.com'
ON CONFLICT DO NOTHING;
