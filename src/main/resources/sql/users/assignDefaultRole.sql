INSERT INTO user_roles (user_id, role_id)
SELECT ?, role_id FROM roles WHERE role_name = 'ROLE_USER'
