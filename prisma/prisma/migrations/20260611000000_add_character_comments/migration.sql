CREATE TABLE `CharacterComment` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `user_id` INTEGER NOT NULL,
    `character_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `content` TEXT NOT NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    `is_blocked` TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

ALTER TABLE `CharacterComment` ADD CONSTRAINT `CharacterComment_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE `CharacterComment` ADD CONSTRAINT `CharacterComment_character_id_fkey` FOREIGN KEY (`character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;

CREATE TABLE `CharacterCommentLike` (
    `user_id` INTEGER NOT NULL,
    `comment_id` INTEGER NOT NULL,
    `created_at` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (`user_id`, `comment_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

ALTER TABLE `CharacterCommentLike` ADD CONSTRAINT `CharacterCommentLike_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
ALTER TABLE `CharacterCommentLike` ADD CONSTRAINT `CharacterCommentLike_comment_id_fkey` FOREIGN KEY (`comment_id`) REFERENCES `CharacterComment`(`id`) ON DELETE CASCADE ON UPDATE CASCADE;
