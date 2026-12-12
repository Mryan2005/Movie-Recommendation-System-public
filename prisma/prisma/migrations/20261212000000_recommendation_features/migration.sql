-- Complete the recommendation fields already declared in schema.prisma.
-- Some installations used manual patches, so keep existing columns and data intact.
CREATE TABLE IF NOT EXISTS `CommentEmotionTag` (
    `id` INT NOT NULL AUTO_INCREMENT,
    `comment_id` INT NOT NULL,
    `comment_type` VARCHAR(20) NOT NULL,
    `sentiment` VARCHAR(10) NULL,
    `emotion_category` VARCHAR(255) NOT NULL,
    `confidence` DOUBLE NOT NULL,
    `raw_response` TEXT NOT NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (`id`),
    INDEX `idx_comment_id` (`comment_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

SET @add_column = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'User' AND column_name = 'favorite_genres'
), 'SELECT 1', 'ALTER TABLE `User` ADD COLUMN `favorite_genres` VARCHAR(500) NOT NULL DEFAULT ''''');
PREPARE recommendation_ddl FROM @add_column;
EXECUTE recommendation_ddl;
DEALLOCATE PREPARE recommendation_ddl;

SET @add_column = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'User' AND column_name = 'use_for_recommendation'
), 'SELECT 1', 'ALTER TABLE `User` ADD COLUMN `use_for_recommendation` BOOLEAN NOT NULL DEFAULT TRUE');
PREPARE recommendation_ddl FROM @add_column;
EXECUTE recommendation_ddl;
DEALLOCATE PREPARE recommendation_ddl;

SET @add_column = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'Movie' AND column_name = 'movie_tags'
), 'SELECT 1', 'ALTER TABLE `Movie` ADD COLUMN `movie_tags` TEXT NOT NULL DEFAULT ('''')');
PREPARE recommendation_ddl FROM @add_column;
EXECUTE recommendation_ddl;
DEALLOCATE PREPARE recommendation_ddl;

SET @add_column = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'movie_comment' AND column_name = 'is_blocked'
), 'SELECT 1', 'ALTER TABLE `movie_comment` ADD COLUMN `is_blocked` BOOLEAN NOT NULL DEFAULT FALSE');
PREPARE recommendation_ddl FROM @add_column;
EXECUTE recommendation_ddl;
DEALLOCATE PREPARE recommendation_ddl;

SET @add_column = IF(EXISTS(
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'CommentEmotionTag' AND column_name = 'sentiment'
), 'SELECT 1', 'ALTER TABLE `CommentEmotionTag` ADD COLUMN `sentiment` VARCHAR(10) NULL');
PREPARE recommendation_ddl FROM @add_column;
EXECUTE recommendation_ddl;
DEALLOCATE PREPARE recommendation_ddl;
