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
