# Frontend design

Mode: Operate. Visual authority: ../_docs/fe/asset-borrowing-wireframes-v9.html.

Use the approved Solid Blue palette (#08759D primary/sidebar, #075D80 hover), white workspaces and panels, light borders (#DFE6EA), and semantic status tints with small line icons. Use self-hosted IBM Plex Sans for interface text and Plus Jakarta Sans for headings, brands, and metric numbers. Fonts are installed through Fontsource and bundled by Vite.

Branding uses the supplied A mark with circular and triangular cutouts, recreated as the shared SVG in public/favicon.svg. The browser favicon retains its original blue. On-page branding uses a CSS mask tinted with the primary #08759D, with a white backing and proportional inset spacing on navigation/authentication surfaces.

Desktop navigation uses a fixed-width 244px sticky sidebar with role-specific navigation and account/logout controls at the bottom. The working area has a fluid container up to 1440px. Below 760px, a mobile brand/menu header reveals the navigation on demand. Tables overflow inside their panels; filters wrap. Sidebar hover uses the approved local glass highlight, with reduced-motion support.

Authentication uses the approved 40/60 split layout: blue brand panel with the wireframe's copy and a restrained white form. Below 620px, show the mobile brand and a single form panel. Login and registration share fields, password visibility controls, feedback, and navigation. Registration requires confirmation and enforces the backend's password limits; it returns to login after account creation.

The admin overview contains three metrics, pending approvals, and the return schedule sorted by due date. All counts and records come from the API. Approved records are read across every page so totals are complete; future reservations are excluded from current loans. Writes refresh the overview. Until the server exposes an aggregate endpoint, this read cost grows with the number of approved requests.

Reuse accessible native modal dialogs for asset/category editing, borrowing, decisions, returns, and request history. Preserve Indonesian labels, visible keyboard focus, loading/empty/error/success states, duplicate-submit protection, and Asia/Jakarta business dates. API roles and session state control access. Preview selectors and sample data are not part of the application.

All data tables alternate white and light-grey (#F4F7F9) body rows, beginning with white. Hover uses a distinct #EAF1F5 highlight. The same striping applies to the employee catalog's stacked rows on mobile.

Table edit/delete actions use pencil/trash icons with muted amber/red foregrounds, pale tinted backgrounds, and subtle borders. Preserve Ubah/Hapus accessible names, contextual native tooltips, disabled states, and confirmation dialogs. Buttons are 36px on desktop and 44px for coarse pointers.

The employee asset catalog groups search and category filters above a lightly tinted optional borrowing-period form. The primary action applies the dates explicitly; edited dates show an unapplied-state message, and the results heading always identifies the applied period or today's date. Asset names lead, with codes underneath. Empty search results offer a filter reset; an empty catalog explains that admin-added assets will appear here. Pagination appears only for multiple pages. On narrow screens, table rows stack into labeled asset entries with full-width request buttons and 44px controls.
