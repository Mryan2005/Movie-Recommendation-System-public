/*
  Warnings:

  - Added the required column `cvName` to the `MovieAndAnimeCharacter` table without a default value. This is not possible if the table is not empty.

*/
-- AlterTable
ALTER TABLE `MovieAndAnimeCharacter` ADD COLUMN `cvName` VARCHAR(255) NOT NULL;

-- CreateTable
CREATE TABLE `Actor` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(255) NOT NULL,
    `introduction` TEXT NOT NULL,
    `image_url` VARCHAR(2048) NOT NULL,

    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `MovieAndActor` (
    `movie_id` INTEGER NOT NULL,
    `actor_id` INTEGER NOT NULL,
    `type` VARCHAR(255) NOT NULL,
    `role` VARCHAR(255) NOT NULL,
    `anime_character_id` INTEGER NOT NULL,

    PRIMARY KEY (`movie_id`, `actor_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserRateActor` (
    `user_id` INTEGER NOT NULL,
    `actor_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `rationale` TEXT NOT NULL,

    PRIMARY KEY (`user_id`, `actor_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserFavoriteMovie` (
    `user_id` INTEGER NOT NULL,
    `movie_id` INTEGER NOT NULL,

    PRIMARY KEY (`user_id`, `movie_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserFavoriteAnimeCharacter` (
    `user_id` INTEGER NOT NULL,
    `anime_character_id` INTEGER NOT NULL,

    PRIMARY KEY (`user_id`, `anime_character_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserFavoriteActor` (
    `user_id` INTEGER NOT NULL,
    `actor_id` INTEGER NOT NULL,

    PRIMARY KEY (`user_id`, `actor_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `MovieAndActor` ADD CONSTRAINT `MovieAndActor_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndActor` ADD CONSTRAINT `MovieAndActor_actor_id_fkey` FOREIGN KEY (`actor_id`) REFERENCES `Actor`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndActor` ADD CONSTRAINT `MovieAndActor_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateActor` ADD CONSTRAINT `UserRateActor_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateActor` ADD CONSTRAINT `UserRateActor_actor_id_fkey` FOREIGN KEY (`actor_id`) REFERENCES `Actor`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserFavoriteMovie` ADD CONSTRAINT `UserFavoriteMovie_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserFavoriteMovie` ADD CONSTRAINT `UserFavoriteMovie_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserFavoriteAnimeCharacter` ADD CONSTRAINT `UserFavoriteAnimeCharacter_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserFavoriteAnimeCharacter` ADD CONSTRAINT `UserFavoriteAnimeCharacter_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserFavoriteActor` ADD CONSTRAINT `UserFavoriteActor_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserFavoriteActor` ADD CONSTRAINT `UserFavoriteActor_actor_id_fkey` FOREIGN KEY (`actor_id`) REFERENCES `Actor`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
