-- 태그에 색을 추가한다. 값은 색의 이름(GRAY, RED, YELLOW, GREEN, BLUE)이며 실제 색 값은 화면이 정한다.
-- 이미 있던 태그는 색을 고르지 않은 것으로 보고 GRAY로 채운다.
alter table tag add column color varchar(20) default 'GRAY' not null;
