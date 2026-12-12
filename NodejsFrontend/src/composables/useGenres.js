import { ref } from 'vue'

export const GENRE_OPTIONS = [
  '动作', '冒险', '奇幻', '科幻', '悬疑', '推理', '恐怖', '惊悚',
  '战争', '历史', '犯罪', '校园', '青春', '职场', '日常', '音乐',
  '体育', '浪漫', '喜剧', '治愈', '爱情', '剧情', '纪录片', '动漫',
  '二次元', '家庭', '武侠', '古装', '都市',
]

const parse = (value) => new Set((value || '').split(/[,，、]/).map((s) => s.trim()).filter(Boolean))

/** Moving a genre to one selection always removes it from the opposite set. */
export function useGenres(initial = '') {
  const selectedGenres = ref(parse(initial))
  const dislikedGenres = ref(new Set())

  function resetGenres(liked, disliked) {
    selectedGenres.value = parse(liked)
    dislikedGenres.value = parse(disliked)
  }

  function toggle(genre, target, opposite) {
    opposite.delete(genre)
    if (target.has(genre)) target.delete(genre)
    else target.add(genre)
  }

  return {
    selectedGenres, dislikedGenres, resetGenres,
    toggleGenre: (genre) => toggle(genre, selectedGenres.value, dislikedGenres.value),
    toggleDislikedGenre: (genre) => toggle(genre, dislikedGenres.value, selectedGenres.value),
  }
}
