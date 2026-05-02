-- CreateTable
CREATE TABLE `UserRateMovie` (
    `user_id` INTEGER NOT NULL,
    `movie_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `rationale` TEXT NOT NULL,

    PRIMARY KEY (`user_id`, `movie_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserRateAnimeCharacter` (
    `user_id` INTEGER NOT NULL,
    `anime_character_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `rationale` TEXT NOT NULL,

    PRIMARY KEY (`user_id`, `anime_character_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `UserRateMovie` ADD CONSTRAINT `UserRateMovie_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateMovie` ADD CONSTRAINT `UserRateMovie_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateAnimeCharacter` ADD CONSTRAINT `UserRateAnimeCharacter_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateAnimeCharacter` ADD CONSTRAINT `UserRateAnimeCharacter_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
