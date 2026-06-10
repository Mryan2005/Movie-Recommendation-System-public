require('dotenv').config({ path: require('node:path').join(__dirname, '.env') });
if (!process.env.DATABASE_URL) throw new Error('DATABASE_URL is required');
const mysql = require('mysql2/promise');
(async () => {
  const conn = await mysql.createConnection(process.env.DATABASE_URL);
  // Remove the "找同好集聚地" trailer text from attributes
  const suffix = '找同好集聚地： 以猫己 我喜欢不喜欢 这个角色';
  const [result] = await conn.query(
    "UPDATE `AnimeCharacter` SET `attributes` = REPLACE(`attributes`, ?, '') WHERE `attributes` LIKE CONCAT('%', ?, '%')",
    [suffix, suffix]
  );
  console.log(`Updated ${result.affectedRows} rows`);

  // Also trim trailing whitespace
  const [trimResult] = await conn.query(
    "UPDATE `AnimeCharacter` SET `attributes` = TRIM(`attributes`) WHERE `attributes` LIKE '%  %' OR `attributes` LIKE '\n%' OR `attributes` LIKE '%\n'"
  );
  console.log(`Trimmed ${trimResult.affectedRows} rows`);

  await conn.end();
  console.log('Done!');
})().catch(e => console.error(e.message));
