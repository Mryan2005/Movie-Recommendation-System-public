CREATE TABLE IF NOT EXISTS `MovieCommentLike` (
  `user_id` INTEGER NOT NULL,
  `comment_id` INTEGER NOT NULL,
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`user_id`, `comment_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

ALTER TABLE `MovieCommentLike` ADD CONSTRAINT `MovieCommentLike_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE `MovieCommentLike` ADD CONSTRAINT `MovieCommentLike_comment_id_fkey` FOREIGN KEY (`comment_id`) REFERENCES `movie_comment`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE `movie_comment` ADD CONSTRAINT `movie_comment_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE `movie_comment` ADD CONSTRAINT `movie_comment_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- 评论情感分类标签表
CREATE TABLE IF NOT EXISTS `CommentEmotionTag` (
  `id` INTEGER NOT NULL AUTO_INCREMENT,
  `comment_id` INTEGER NOT NULL,
  `comment_type` VARCHAR(20) NOT NULL COMMENT 'movie 或 character',
  `emotion_category` VARCHAR(20) NOT NULL COMMENT '感动/热血/欢乐/浪漫/悬疑/恐怖/治愈/黑暗',
  `confidence` FLOAT NOT NULL DEFAULT 0 COMMENT '置信度 0~1',
  `raw_response` TEXT COMMENT 'DeepSeek API 原始响应 JSON',
  `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  INDEX `idx_comment_id` (`comment_id`),
  INDEX `idx_emotion_category` (`emotion_category`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
