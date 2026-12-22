# Product context

An office asset borrowing application for employees and administrators.
Employees browse assets, request a borrowing period, and review their own request history.
Administrators maintain assets/categories, approve or reject requests with notes, and record returns.

The React JavaScript frontend integrates with the implemented Spring Boot backend through cookie sessions and CSRF-protected REST requests.
Visual authority: ../_docs/fe/asset-borrowing-wireframes (1).html.
API authority: ../_docs/fe/asset-borrowing-api-contracts.md and the implemented backend.
Language: Indonesian. Business timezone: Asia/Jakarta.
Usage: desktop office tasks with responsive access on smaller screens.
Authentication and server roles control navigation. Lists, availability, status history, and writes use real API data.
