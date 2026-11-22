---
name: Focused Study Sanctuary
colors:
  surface: '#f9f9f7'
  surface-dim: '#dadad8'
  surface-bright: '#f9f9f7'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f4f4f2'
  surface-container: '#eeeeec'
  surface-container-high: '#e8e8e6'
  surface-container-highest: '#e2e3e1'
  on-surface: '#1a1c1b'
  on-surface-variant: '#444654'
  inverse-surface: '#2f3130'
  inverse-on-surface: '#f1f1ef'
  outline: '#747686'
  outline-variant: '#c4c5d6'
  surface-tint: '#3052d2'
  primary: '#1a40c2'
  on-primary: '#ffffff'
  primary-container: '#3b5bdb'
  on-primary-container: '#e2e5ff'
  inverse-primary: '#b8c3ff'
  secondary: '#5c5e65'
  on-secondary: '#ffffff'
  secondary-container: '#dedfe8'
  on-secondary-container: '#60626a'
  tertiary: '#9f110a'
  on-tertiary: '#ffffff'
  tertiary-container: '#c22e21'
  on-tertiary-container: '#ffdfda'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#dde1ff'
  primary-fixed-dim: '#b8c3ff'
  on-primary-fixed: '#001355'
  on-primary-fixed-variant: '#0736ba'
  secondary-fixed: '#e1e2ea'
  secondary-fixed-dim: '#c4c6ce'
  on-secondary-fixed: '#191c22'
  on-secondary-fixed-variant: '#44474d'
  tertiary-fixed: '#ffdad5'
  tertiary-fixed-dim: '#ffb4a8'
  on-tertiary-fixed: '#410000'
  on-tertiary-fixed-variant: '#930303'
  background: '#f9f9f7'
  on-background: '#1a1c1b'
  surface-variant: '#e2e3e1'
typography:
  display-hero:
    fontFamily: Inter
    fontSize: 44px
    fontWeight: '600'
    lineHeight: 56px
    letterSpacing: -0.02em
  display-hero-mobile:
    fontFamily: Inter
    fontSize: 32px
    fontWeight: '600'
    lineHeight: 40px
    letterSpacing: -0.015em
  headline-lg:
    fontFamily: Inter
    fontSize: 32px
    fontWeight: '600'
    lineHeight: 42px
    letterSpacing: -0.015em
  headline-lg-mobile:
    fontFamily: Inter
    fontSize: 26px
    fontWeight: '600'
    lineHeight: 34px
    letterSpacing: -0.01em
  headline-md:
    fontFamily: Inter
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-sm:
    fontFamily: Inter
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
    letterSpacing: -0.005em
  body-lg:
    fontFamily: Inter
    fontSize: 18px
    fontWeight: '400'
    lineHeight: 30px
  body-md:
    fontFamily: Inter
    fontSize: 18px
    fontWeight: '400'
    lineHeight: 28px
  body-sm:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  label-md:
    fontFamily: Inter
    fontSize: 15px
    fontWeight: '500'
    lineHeight: 20px
  label-sm:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '600'
    lineHeight: 16px
    letterSpacing: 0.02em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1.5rem
  gutter-mobile: 1rem
  margin: 2rem
  margin-mobile: 1rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2.5rem
---

## Brand & Style
The design system embodies an intentional, distraction-free environment engineered for sustained cognitive focus and retention. Designed for self-directed learners, researchers, and students, the aesthetic strips away the visual noise commonly associated with automated software—specifically eschewing futuristic glowing gradients, decorative sparkles, and artificial gamification.

The aesthetic fuses modern **minimalism** with quiet, utility-first clarity. Interfaces present an atmosphere of calm composure: spacious margins, tangible warm paper tones, decisive contrast, and reliable visual geometry. Every pixel supports deep intellectual immersion, treating the digital canvas as high-grade physical stationery rather than an aggressive feed.

## Colors
The color architecture enforces deliberate restraint to minimize visual fatigue during prolonged study sessions. 

- **Primary Canvas & Neutral Tiers:** `#FAFAF8` serves as the canvas backdrop, softened from clinical white to emulate unbleached archival paper. Content containers sit on pure `#FFFFFF` with warm hairline borders (`#E4E4DF`) to establish structural hierarchy. Muted fills (`#F1F1ED`) provide soft contrast for auxiliary containers and passive tags.
- **Text & Reading Hierarchy:** The primary typography color is an uncompromising near-black (`#1A1D23`), guaranteeing optimal legibility. Supporting metadata and secondary labels use `#555A64`. Low-contrast light grey body text is strictly prohibited.
- **Accents:** `#3B5BDB` (Calm Blue) functions as the singular focal trigger across interactions—powering primary actions, selected navigation indicators, and keyboard focus states.
- **Destructive Signals:** `#B42318` (Muted Red) is reserved exclusively for irreversible destructive events and critical alerts, paired with `#FEF3F2` background surfaces and `#FECDCA` containment outlines.

## Typography
Inter provides systematic, utilitarian precision with humanist open counters. 

- **Scale Floor:** Standard running body copy is anchored at an 18px minimum (`body-md` and `body-lg`) to preserve ease of reading over extended study sessions. 
- **Vertical Flow:** Line heights are deliberately relaxed (1.5x–1.65x) to maintain clear horizontal reading tracks across complex notes and academic transcripts. 
- **Headings:** Headings employ tight tracking (`-0.01em` to `-0.02em`) with medium-to-semibold weights (`500`–`600`), establishing clean structure without looking loud or editorialized.

## Layout & Spacing
The layout model employs a responsive 12-column fluid grid system bounded by a maximum readable content width of 1280px for standard views and 760px for reading/study modes.

- **Breakpoints:**
  - **Desktop (1024px+):** 12-column grid, 24px (`1.5rem`) gutters, 32px (`2rem`) page margins.
  - **Tablet (640px–1023px):** 8-column grid, 20px (`1.25rem`) gutters, 24px (`1.5rem`) page margins.
  - **Mobile (<640px):** 4-column grid, 16px (`1rem`) gutters, 16px (`1rem`) canvas margins. Sidebars collapse into bottom utility bars or off-canvas drawers.
- **Rhythm:** Spacing follows an 8pt increment model. Component gaps and structural margins avoid cramped densities, allowing interface elements to exist with generous negative space.

## Elevation & Depth
Depth is articulated primarily through **tonal separation** and **subtle ambient containment** rather than prominent multi-layered shadows.

- **Surface Tiers:** Backgrounds sit at base level (`#FAFAF8`). Elevated workspaces, content boards, and cards sit on white surfaces (`#FFFFFF`).
- **Boundaries:** Cards, panels, and containers utilize a single 1px hairline border (`#E4E4DF`) to maintain razor-sharp perimeter definition.
- **Ambient Shadow:** Elevated components use an understated, whisper-soft shadow (`0 1px 3px rgba(26, 29, 35, 0.04), 0 1px 2px rgba(26, 29, 35, 0.02)`). Dropdowns, popovers, and dialogs step up to a floating elevation (`0 4px 16px rgba(26, 29, 35, 0.08)`) combined with the standard 1px border. Glowing halos, lens reflections, and blurred backdrop gradients are never permitted.

## Shapes
Geometry emphasizes calm order and approachable discipline.

- **Cards, Panels, and Inputs:** Uniform 12px corner radii (`rounded-xl` / `0.75rem`), yielding a cohesive softened profile without appearing overly bubbly.
- **Action Controls:** Buttons and standard interactive controls align with the 12px system (`rounded-xl`).
- **Tags & Status Badges:** Fully circular pill shapes (`rounded-full`) differentiate metadata chips and status pills from structural containers.

## Components

### Buttons
- **Primary:** Solid `#3B5BDB` fill, crisp `#FFFFFF` text, `px-5 py-2.5`, 12px border radius (`rounded-xl`), font weight 500 (`label-md`). Hover transitions to `#324ec2`. Focus displays a clean 2px offset ring in `#3B5BDB`.
- **Secondary:** Pure `#FFFFFF` background, 1px solid border (`#E4E4DF`), text `#1A1D23`, `px-5 py-2.5`, 12px border radius. Hover introduces `#F1F1ED` background tint with a `#3B5BDB` outline hover state.
- **Destructive:** Solid or outlined `#B42318` text and states, strictly isolated to irreversible removal actions.

### Badges & Chips
- **Coming Soon Badge:** Small status pill featuring a `#F1F1ED` background, `#555A64` text, `text-xs` (12px), semibold (`font-semibold`), `px-2.5 py-0.5`, with fully rounded ends (`rounded-full`).
- **Active Navigation Pill:** Tinted `#3B5BDB` at 10% opacity with solid `#3B5BDB` text, or filled `#3B5BDB` with `#FFFFFF` text, `px-4 py-2` rounded-xl.

### Form Inputs & Checkboxes
- **Text Inputs:** Solid `#FFFFFF` fill, 1px border in `#E4E4DF`, 12px radius, text in `#1A1D23` at 18px (`body-md`), internal padding `px-4 py-3`. Focus applies a 1px `#3B5BDB` border and an outer 3px ring in `rgba(59, 91, 219, 0.15)`.
- **Checkboxes & Radios:** 18px base squares (rounded-md for check, rounded-full for radio), 1.5px border `#E4E4DF`, checking activates solid `#3B5BDB` with a white tick.

### Cards & Panels
- White container (`#FFFFFF`), 12px radius, 1px border (`#E4E4DF`), subtle ambient base shadow. Padding follows `space-lg` (24px) for concise widgets and `space-xl` (40px) for prolonged study exercises.

### Empty States
- Centered, minimalist card panel on `#FAFAF8` or pure `#FFFFFF`. 
- Structure: Generous padding (48px+), no whimsical or playful illustrations. Comprises one clear, supportive headline, exactly one brief contextual sentence (`#555A64`), and a single primary CTA button.

### Error & Notification Banners
- Non-modal alert container: `#FEF3F2` background, 1px `#FECDCA` border, `#B42318` typography, 12px radius, `px-4 py-3`. Language must remain calm, specific, and direct, excluding cryptic raw exception codes or jargon.