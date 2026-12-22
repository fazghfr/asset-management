# Frontend design

Mode: Operate. Follow the supplied HTML wireframe.

Use Arial/Helvetica, a light gray page, white panels, neutral gray borders, dark primary buttons, and grayscale status badges. Keep the 1200px content container, 420px login panel, top account header, underlined section navigation, and dense tables. Preserve Indonesian labels.

Use shared brand, field, status, and table components. Table overflow stays inside the panel; filters wrap on small screens. Native controls retain visible keyboard focus and explicit labels. Use native modal dialogs for the wireframe's create/edit, borrowing, decision, return, and detail flows.

Loading, empty, error, success, and pending submission states use the existing neutral palette. Disable writes while a submission is pending. The API provides account identity, permissions, data, availability, and status history. No preview navigation or simulated records are shipped.
