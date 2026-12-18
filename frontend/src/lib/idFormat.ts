/** 사용자 ID와 조직 ID의 형식. 입력을 돕기 위한 것이고 최종 판단은 서버가 한다. */
export const ID_PATTERN = '[a-z][a-z0-9._\\-]{3,19}'

export const ID_GUIDE = '4~20자, 영문 소문자로 시작. 영문 소문자, 숫자, . _ - 만 쓸 수 있습니다.'

/** 대문자는 입력 단계에서 받지 않는다. */
export function withoutUppercase(value: string): string {
  return value.replace(/[A-Z]/g, '')
}
