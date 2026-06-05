# Meow Frontend MD3 Style Guide

This frontend should stay close to Material Design 3 and Vuetify native behavior.

## Core Direction

- Prefer Vuetify native component structure and states before adding custom wrappers.
- Use calm surfaces, clear hierarchy, and restrained motion.
- Avoid visual treatments that feel glossy, inflated, or decorative without purpose.

## Color Rules

- Use theme roles from `src/plugins/vuetify.ts` instead of hard-coded brand colors whenever possible.
- Prefer `primary`, `primary-container`, `secondary-container`, `surface`, `surface-container-*`, `outline`, and matching `on-*` roles.
- When switching accent colors, related surfaces should tint lightly instead of staying neutral white or near-black.
- Error and success states should remain readable and subtle; avoid neon saturation.

## Surface Rules

- Default page and card backgrounds should come from `background` and `surface-container-*`.
- Prefer borders and tone changes over large shadows.
- Use `surface-container-low` or `surface-container` for cards before using `surface`.
- Keep elevation low. If a shadow is necessary, it should be small and quiet.

## Shape Rules

- Prefer moderate radii such as `12px`, `16px`, `18px`, `20px`, or Vuetify rounded props.
- Avoid oversized pill shapes unless the component is explicitly chip-like.
- Navigation active states should feel compact and geometric, not blob-like.

## Motion Rules

- Prefer subtle background-color, border-color, and opacity transitions.
- Avoid translate and scale interactions for ordinary cards and buttons unless there is a strong UX reason.
- Hover states should usually read as tonal changes, not lift or bounce.

## Typography Rules

- Keep weights near `400`, `500`, or `600`.
- Avoid `850` or `900` except for rare display moments.
- Avoid all-caps labels unless the pattern is already established by Vuetify or the feature truly needs it.

## Navigation Rules

- Sidebar and top bar should follow Vuetify drawer/list patterns closely.
- In rail mode, prefer fixing spacing around native list item slots instead of replacing Vuetify layout behavior.
- Theme controls belong on the far right of the top bar.

## SCSS Organization

- Keep shared shell and token-adjacent rules in `src/styles/app.scss` and `src/styles/layout.scss`.
- Keep page-specific styling inside the matching page stylesheet.
- When touching an older stylesheet, remove obsolete gradients, heavy shadows, and duplicate state styles nearby instead of adding another layer on top.
