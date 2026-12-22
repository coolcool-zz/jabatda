-- 계정 잠금을 없앤다. 비밀번호를 틀린 횟수를 세지 않고 계정을 잠그지 않으므로 두 컬럼이 필요 없다.
-- 잠겨 있던 계정은 이 마이그레이션 뒤로 원래 비밀번호로 다시 로그인할 수 있다.
alter table users drop column status;
alter table users drop column failed_login_count;
