-- CreateTable
CREATE TABLE `Movie` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `url` VARCHAR(2048) NOT NULL,
    `title` VARCHAR(2048) NOT NULL,
    `poster_image_url` VARCHAR(2048) NOT NULL,
    `main_type` VARCHAR(255) NOT NULL,
    `synopsis` TEXT NOT NULL,
    `celebrities` TEXT NOT NULL,
    `director` VARCHAR(255) NOT NULL,
    `writer` VARCHAR(255) NOT NULL,
    `cast` TEXT NOT NULL,
    `genre` VARCHAR(255) NOT NULL,
    `country_region` VARCHAR(255) NOT NULL,
    `language` VARCHAR(255) NOT NULL,
    `seasons` INTEGER NOT NULL,
    `episodes` INTEGER NOT NULL,
    `runtime` INTEGER NOT NULL,
    `aka` TEXT NOT NULL,
    `imdb` VARCHAR(255) NOT NULL,
    `release_premiere` VARCHAR(2048) NOT NULL,

    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `AnimeCharacter` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `character_url` VARCHAR(255) NOT NULL,
    `name` VARCHAR(255) NOT NULL,
    `attributes` TEXT NOT NULL,
    `content` TEXT NOT NULL,
    `image_url` VARCHAR(2048) NOT NULL,

    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `Actor` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(255) NOT NULL,
    `introduction` TEXT NOT NULL,
    `image_url` VARCHAR(2048) NOT NULL,

    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `MovieAndAnimeCharacter` (
    `movie_id` INTEGER NOT NULL,
    `anime_character_id` INTEGER NOT NULL,
    `cvName` VARCHAR(255) NOT NULL,

    PRIMARY KEY (`movie_id`, `anime_character_id`)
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
CREATE TABLE `User` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `username` VARCHAR(191) NOT NULL,
    `nickname` VARCHAR(255) NOT NULL,
    `password` VARCHAR(1024) NOT NULL,
    `email` VARCHAR(191) NOT NULL,
    `sex` INTEGER NOT NULL DEFAULT 0,
    `age` INTEGER NOT NULL DEFAULT 0,
    `avatar` VARCHAR(2048) NOT NULL DEFAULT '',
    `createdAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    `updatedAt` DATETIME(3) NOT NULL,
    `city` VARCHAR(1024) NOT NULL DEFAULT '',
    `personal_signature` VARCHAR(2048) NOT NULL DEFAULT '',
    `isDeleted` BOOLEAN NOT NULL DEFAULT false,
    `self_introduction` TEXT NOT NULL,

    UNIQUE INDEX `User_username_key`(`username`),
    UNIQUE INDEX `User_email_key`(`email`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserRateMovie` (
    `user_id` INTEGER NOT NULL,
    `movie_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `rationale` TEXT NOT NULL,
    `isBlocked` BOOLEAN NOT NULL DEFAULT false,

    PRIMARY KEY (`user_id`, `movie_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserRateAnimeCharacter` (
    `user_id` INTEGER NOT NULL,
    `anime_character_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `rationale` TEXT NOT NULL,
    `isBlocked` BOOLEAN NOT NULL DEFAULT false,

    PRIMARY KEY (`user_id`, `anime_character_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `UserRateActor` (
    `user_id` INTEGER NOT NULL,
    `actor_id` INTEGER NOT NULL,
    `rating` INTEGER NOT NULL,
    `rationale` TEXT NOT NULL,
    `isBlocked` BOOLEAN NOT NULL DEFAULT false,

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

-- CreateTable
CREATE TABLE `UserSearchHistory` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `user_id` INTEGER NOT NULL,
    `keyword` VARCHAR(255) NOT NULL,
    `search_time` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `Admin` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `username` VARCHAR(191) NOT NULL,
    `password` VARCHAR(1024) NOT NULL,
    `email` VARCHAR(191) NOT NULL,
    `createdAt` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    `updatedAt` DATETIME(3) NOT NULL,
    `role_id` INTEGER NOT NULL,

    UNIQUE INDEX `Admin_username_key`(`username`),
    UNIQUE INDEX `Admin_email_key`(`email`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `AdminRole` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `name` VARCHAR(255) NOT NULL,
    `description` TEXT NOT NULL,

    UNIQUE INDEX `AdminRole_name_key`(`name`),
    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- CreateTable
CREATE TABLE `AdminOperationLog` (
    `id` INTEGER NOT NULL AUTO_INCREMENT,
    `admin_id` INTEGER NOT NULL,
    `operation` TEXT NOT NULL,
    `timestamp` DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

    PRIMARY KEY (`id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `MovieAndAnimeCharacter` ADD CONSTRAINT `MovieAndAnimeCharacter_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndAnimeCharacter` ADD CONSTRAINT `MovieAndAnimeCharacter_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndActor` ADD CONSTRAINT `MovieAndActor_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndActor` ADD CONSTRAINT `MovieAndActor_actor_id_fkey` FOREIGN KEY (`actor_id`) REFERENCES `Actor`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndActor` ADD CONSTRAINT `MovieAndActor_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateMovie` ADD CONSTRAINT `UserRateMovie_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateMovie` ADD CONSTRAINT `UserRateMovie_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateAnimeCharacter` ADD CONSTRAINT `UserRateAnimeCharacter_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `UserRateAnimeCharacter` ADD CONSTRAINT `UserRateAnimeCharacter_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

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

-- AddForeignKey
ALTER TABLE `UserSearchHistory` ADD CONSTRAINT `UserSearchHistory_user_id_fkey` FOREIGN KEY (`user_id`) REFERENCES `User`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `Admin` ADD CONSTRAINT `Admin_role_id_fkey` FOREIGN KEY (`role_id`) REFERENCES `AdminRole`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `AdminOperationLog` ADD CONSTRAINT `AdminOperationLog_admin_id_fkey` FOREIGN KEY (`admin_id`) REFERENCES `Admin`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
