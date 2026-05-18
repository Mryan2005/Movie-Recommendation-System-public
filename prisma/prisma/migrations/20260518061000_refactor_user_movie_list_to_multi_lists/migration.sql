-- CreateTable
CREATE TABLE `UserMovieList` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `user_id` INTEGER NOT NULL,
    `name` VARCHAR(255) NOT NULL,
    `createdAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    `updatedAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    UNIQUE INDEX `UserMovieList_user_id_name_key`(`user_id`, `name`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- Seed default list for users who already have movie list items
INSERT INTO `UserMovieList` (`user_id`, `name`)
SELECT DISTINCT `user_id`, '默认片单'
FROM `UserMovieListItem`;

-- AlterTable
ALTER TABLE `UserMovieListItem`
    ADD COLUMN `list_id` INTEGER NULL;

-- Data migration from old structure to new structure
UPDATE `UserMovieListItem` i
JOIN `UserMovieList` l
  ON l.user_id = i.user_id
 AND l.name = '默认片单'
SET i.list_id = l.id;

-- Drop old constraints and column
ALTER TABLE `UserMovieListItem` DROP FOREIGN KEY `UserMovieListItem_user_id_fkey`;
DROP INDEX `UserMovieListItem_user_id_movie_id_key` ON `UserMovieListItem`;
ALTER TABLE `UserMovieListItem` DROP COLUMN `user_id`;

-- Finalize list_id constraint and uniqueness
ALTER TABLE `UserMovieListItem`
    MODIFY `list_id` INTEGER NOT NULL;

CREATE UNIQUE INDEX `UserMovieListItem_list_id_movie_id_key` ON `UserMovieListItem`(`list_id`, `movie_id`);

-- AddForeignKey
ALTER TABLE `UserMovieList` ADD CONSTRAINT `UserMovieList_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
ALTER TABLE `UserMovieListItem` ADD CONSTRAINT `UserMovieListItem_list_id_fkey` FOREIGN KEY (`list_id`) REFERENCES `UserMovieList`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
