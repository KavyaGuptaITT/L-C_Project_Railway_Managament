/* =====================================================================
   Creates the SQL login the application connects with, and gives it
   read/write access to RailwayDB only (no schema changes, no admin rights).

   Run after schema.sql, choosing your own password:
     sqlcmd -S localhost -E -i database/create_app_login.sql -v AppPassword="Your#Strong1Password"

   Then put the same login and password in config/config.properties
   (that file is git-ignored, so the password never reaches the repository).
   Requires "SQL Server and Windows Authentication" mode on the server.
   ===================================================================== */

USE master;
GO

IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE name = 'railway_app')
    CREATE LOGIN railway_app WITH PASSWORD = '$(AppPassword)', CHECK_POLICY = ON, DEFAULT_DATABASE = RailwayDB;
ELSE
    ALTER LOGIN railway_app WITH PASSWORD = '$(AppPassword)';
GO

USE RailwayDB;
GO

IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = 'railway_app')
    CREATE USER railway_app FOR LOGIN railway_app;
GO

ALTER ROLE db_datareader ADD MEMBER railway_app;
ALTER ROLE db_datawriter ADD MEMBER railway_app;
GO

PRINT 'Login railway_app can now read and write RailwayDB.';
GO
