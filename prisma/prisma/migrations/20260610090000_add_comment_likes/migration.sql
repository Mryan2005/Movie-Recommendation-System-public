-- CreateTable
CREATE TABLE `movie_comment_like` (
    `user_id` INTEGER NOT NULL,
    `comment_id` INTEGER NOT NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (`user_id`, `comment_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `movie_comment_like` ADD CONSTRAINT `movie_comment_like_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `user`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `movie_comment_like` ADD CONSTRAINT `movie_comment_like_comment_id_fkey` FOREIGN KEY (`comment_id`) REFERENCES `movie_comment`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
