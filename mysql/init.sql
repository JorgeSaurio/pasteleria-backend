-- Una base de datos por microservicio (cada servicio es dueño de sus tablas).
-- Las tablas las crea Hibernate al arrancar (ddl-auto=update).
CREATE DATABASE IF NOT EXISTS milsabores_productos CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS milsabores_usuarios CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

GRANT ALL PRIVILEGES ON milsabores_productos.* TO 'milsabores'@'%';
GRANT ALL PRIVILEGES ON milsabores_usuarios.* TO 'milsabores'@'%';
FLUSH PRIVILEGES;
