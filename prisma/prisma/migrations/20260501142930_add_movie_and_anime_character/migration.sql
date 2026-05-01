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
CREATE TABLE `MovieAndAnimeCharacter` (
    `movie_id` INTEGER NOT NULL,
    `anime_character_id` INTEGER NOT NULL,

    PRIMARY KEY (`movie_id`, `anime_character_id`)
) DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- AddForeignKey
ALTER TABLE `MovieAndAnimeCharacter` ADD CONSTRAINT `MovieAndAnimeCharacter_movie_id_fkey` FOREIGN KEY (`movie_id`) REFERENCES `Movie`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE `MovieAndAnimeCharacter` ADD CONSTRAINT `MovieAndAnimeCharacter_anime_character_id_fkey` FOREIGN KEY (`anime_character_id`) REFERENCES `AnimeCharacter`(`id`) ON DELETE RESTRICT ON UPDATE CASCADE;
