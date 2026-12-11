import { AppLayout } from '../../../components/AppLayout'
import { Button } from '../../../components/Button'
import { ErrorAlert } from '../../../components/ErrorAlert'
import { Logo } from '../../../components/Logo'
import { NavItem } from '../../../components/NavItem'
import { Panel } from '../../../components/Panel'
import { StatCard } from '../../../components/StatCard'
import { TextField } from '../../../components/TextField'
import { useLocationHash } from '../hooks/useLocationHash'
import { ColorSwatch } from './ColorSwatch'
import { GuideSection } from './GuideSection'
import { SlotDemo } from './SlotDemo'
import styles from './StyleGuidePage.module.css'

const SECTIONS = [
  { id: 'color', title: '색' },
  { id: 'type', title: '글자' },
  { id: 'logo', title: '로고' },
  { id: 'button', title: '버튼' },
  { id: 'field', title: '입력란' },
  { id: 'alert', title: '오류 안내' },
  { id: 'panel', title: '패널과 통계' },
  { id: 'slot', title: '예약 칸' },
]

const BRAND_COLORS = [
  { name: 'Midnight Blue Gray', token: '--color-deep', hex: '#202D3A' },
  { name: 'Slate Blue', token: '--color-slate', hex: '#46596B' },
  { name: 'Steel Blue', token: '--color-steel', hex: '#71869A' },
  { name: 'Mist Blue', token: '--color-mist', hex: '#C8D3DC' },
  { name: 'Ice Gray', token: '--color-ice', hex: '#E8EDF1' },
  { name: 'Cloud White', token: '--color-cloud', hex: '#F6F8FA' },
]

const STATUS_COLORS = [
  { name: '성공', token: '--color-success', hex: '#4F8A72' },
  { name: '주의', token: '--color-warning', hex: '#C18A45' },
  { name: '오류', token: '--color-error', hex: '#C65F63' },
  { name: '안내', token: '--color-info', hex: '#71869A' },
  { name: '오류 문구', token: '--color-error-strong', hex: '#A84449' },
  { name: '오류 바탕', token: '--color-error-surface', hex: '#F9E9E9' },
]

export function StyleGuidePage() {
  const hash = useLocationHash()
  const activeId = hash ? hash.slice(1) : SECTIONS[0].id

  return (
    <AppLayout
      navigation={SECTIONS.map((section) => (
        <NavItem
          key={section.id}
          href={`#${section.id}`}
          isActive={section.id === activeId}
        >
          {section.title}
        </NavItem>
      ))}
    >
      <div className={styles.page}>
        <header className={styles.intro}>
          <h1>디자인 컴포넌트</h1>
          <p>
            브랜드 가이드를 코드로 옮긴 공용 컴포넌트와 토큰을 모아 보여줍니다.
          </p>
        </header>

        <GuideSection
          id="color"
          title="색"
          description="컴포넌트에서는 색 값을 직접 적지 않고 tokens.css의 변수를 씁니다."
        >
          <h3 className={styles.subtitle}>브랜드 색</h3>
          <div className={styles.swatches}>
            {BRAND_COLORS.map((color) => (
              <ColorSwatch key={color.token} {...color} />
            ))}
          </div>
          <h3 className={styles.subtitle}>상태 색</h3>
          <div className={styles.swatches}>
            {STATUS_COLORS.map((color) => (
              <ColorSwatch key={color.token} {...color} />
            ))}
          </div>
        </GuideSection>

        <GuideSection id="type" title="글자">
          <Panel>
            <div className={styles.stack}>
              <h1>제목 1 — 필요한 순간을 정확하게 잡다</h1>
              <h2>제목 2 — 필요한 순간을 정확하게 잡다</h2>
              <h3>제목 3 — 필요한 순간을 정확하게 잡다</h3>
              <p>본문 — 조직의 자원과 사람, 예약을 한곳에서 정돈합니다.</p>
              <p className={styles.secondary}>
                보조 글자 — 조직의 자원과 사람, 예약을 한곳에서 정돈합니다.
              </p>
              <p className={styles.muted}>
                흐린 글자 — 조직의 자원과 사람, 예약을 한곳에서 정돈합니다.
              </p>
            </div>
          </Panel>
        </GuideSection>

        <GuideSection
          id="logo"
          title="로고"
          description="기본형은 느낌표 없이 쓰고, 예약 완료처럼 성공을 알리는 순간에만 느낌표를 붙입니다."
        >
          <div className={styles.columns}>
            <div className={styles.logoCard}>
              <Logo size={48} />
              <span className={styles.muted}>기본형 · 밝은 바탕</span>
            </div>
            <div className={`${styles.logoCard} ${styles.dark}`}>
              <Logo size={48} tone="onDark" hasExclamation />
              <span className={styles.onDarkMuted}>강조형 · 어두운 바탕</span>
            </div>
          </div>
        </GuideSection>

        <GuideSection
          id="button"
          title="버튼"
          description="브랜드 가이드에 버튼 규정이 없어 임시로 정한 모양입니다."
        >
          <div className={styles.row}>
            <Button>예약하기</Button>
            <Button variant="secondary">취소</Button>
            <Button disabled>예약하기</Button>
            <Button variant="secondary" disabled>
              취소
            </Button>
          </div>
        </GuideSection>

        <GuideSection id="field" title="입력란">
          <div className={styles.columns}>
            <Panel>
              <TextField label="자원 이름" placeholder="예: 3층 회의실" />
            </Panel>
            <Panel>
              <TextField
                label="자원 이름"
                placeholder="자원 이름을 입력해 주세요."
                error="자원 이름은 필수 입력 항목입니다."
              />
            </Panel>
          </div>
        </GuideSection>

        <GuideSection
          id="alert"
          title="오류 안내"
          description="색만으로 전달하지 않고 아이콘과 문구를 함께 씁니다."
        >
          <ErrorAlert title="예약을 완료하지 못했어요.">
            선택한 시간에 이미 예약이 있어요. 다른 시간을 선택해 주세요.
          </ErrorAlert>
        </GuideSection>

        <GuideSection
          id="panel"
          title="패널과 통계"
          description="숫자는 모양을 보여주기 위한 예시입니다."
        >
          <div className={styles.stats}>
            <StatCard label="전체 자원" value="24" />
            <StatCard label="오늘 예약" value="12" />
            <StatCard label="사용 가능" value="08" />
          </div>
          <div className={styles.gapTop}>
            <Panel>
              <h3>패널</h3>
              <p className={styles.secondary}>
                내용을 묶어 보여주는 흰 바탕의 상자입니다.
              </p>
            </Panel>
          </div>
        </GuideSection>

        <GuideSection id="slot" title="예약 칸">
          <Panel>
            <SlotDemo />
          </Panel>
        </GuideSection>
      </div>
    </AppLayout>
  )
}
