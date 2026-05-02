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
