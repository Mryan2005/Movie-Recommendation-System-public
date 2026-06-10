require('dotenv').config({ path: require('node:path').join(__dirname, '.env') });
if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is required');
const mysql = require('mysql2/promise');
(async () => {
  const conn = await mysql.createConnection(process.env.DATABASE_URL);
  await conn.query("ALTER TABLE `movie_comment` ADD COLUMN `is_blocked` TINYINT(1) NOT NULL DEFAULT 0");
  console.log('Added is_blocked column');
  await conn.end();
})().catch(e => { if(e.message.includes('Duplicate')) console.log('Already exists'); else console.error(e.message); });
