/** 조직을 직접 만들 때 보내는 내용. 첫 관리자 계정을 함께 만든다. */
export type NewTenant = {
  id: string
  name: string
  timezone: string
  admin: {
    loginId: string
    name: string
    email: string
  }
}
