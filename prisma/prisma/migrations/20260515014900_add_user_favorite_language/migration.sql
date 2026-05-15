-- DropForeignKey
ALTER TABLE `UserMovieListItem` DROP FOREIGN KEY `UserMovieListItem_movie_id_fkey`;

-- DropIndex
DROP INDEX `UserMovieListItem_movie_id_fkey` ON `UserMovieListItem`;

-- AlterTable
ALTER TABLE `UserMovieListItem` ALTER COLUMN `updatedAt` DROP DEFAULT;
