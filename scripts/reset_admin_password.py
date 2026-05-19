import bcrypt

password = b"Qaz1231212"
hashed = bcrypt.hashpw(password, bcrypt.gensalt(rounds=10, prefix=b"2a")).decode()
sql = f"UPDATE users SET password = '{hashed}' WHERE username = 'admin';\n"
path = __file__.replace("reset_admin_password.py", "reset-admin-pw.sql")
with open(path, "w", encoding="utf-8") as f:
    f.write(sql)
print(hashed)
