const paths = {
  search: 'm21 21-5-5M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0',
  refresh: 'M20 7v5h-5M4 17v-5h5M6 6a8 8 0 0 1 13 3M18 18A8 8 0 0 1 5 15',
  edit: 'm15 5 4 4M4 20l4-1L20 7a2.8 2.8 0 0 0-4-4L4 15Z',
  delete: 'M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7M14 10v7',
  overview: 'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
  assets: 'm3 7 9-4 9 4v10l-9 4-9-4Zm0 0 9 4 9-4M12 11v10M7.5 5l9 4',
  categories: 'M3 5h7l2 2h9v13H3z',
  requests: 'M9 5H5v16h14V5h-4M9 3h6v4H9zM8 13l2 2 6-6',
  history: 'M3 11a9 9 0 1 1 2 7M3 4v7h7M12 7v5l3 2',
  logout: 'M9 4H4v16h5M14 8l4 4-4 4M8 12h13',
  menu: 'M4 6h16M4 12h16M4 18h16',
  clock: 'M12 8v4l3 2M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0',
  calendar: 'M5 5h14v16H5zM8 3v4M16 3v4M5 10h14',
  check: 'm5 12 4 4L19 6',
  cross: 'm6 6 12 12M6 18 18 6',
  arrow: 'M4 12h16m-6-6 6 6-6 6',
  unavailable: 'M5 5l14 14M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0',
}
export function Icon({ name, className = '' }) {
  return (
    <svg
      className={className}
      width="18"
      height="18"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={paths[name] || paths.assets} />
    </svg>
  )
}
