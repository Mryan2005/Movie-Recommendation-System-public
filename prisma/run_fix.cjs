require('dotenv').config({ path: require('node:path').join(__dirname, '.env') });
if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is required');
const mysql = require('mysql2/promise');
const fs = require('fs');

(async () => {
  const conn = await mysql.createConnection(process.env.DATABASE_URL);

  const sql = fs.readFileSync('fix_migrations.sql', 'utf8');
  const stmts = sql.split(';').filter(s => s.trim());

  for (const stmt of stmts) {
    try {
      await conn.query(stmt);
      console.log('OK:', stmt.trim().split('\n')[0].substring(0, 60));
    } catch(e) {
      console.log('SKIP:', e.message.split('\n')[0].substring(0, 80));
    }
  }

  await conn.end();
  console.log('Done!');
})().catch(e => { console.error(e.message); process.exit(1); });
