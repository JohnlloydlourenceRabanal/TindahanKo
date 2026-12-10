import React from 'react';

export function PaginationBar({ page = 0, totalPages = 1, totalElements = 0, label = 'records', onPageChange }) {
  if (totalElements <= 0) return null;

  return (
    <div
      style={{
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'center',
        marginTop: '14px',
        paddingTop: '12px',
        borderTop: '1px solid var(--border)',
        flexWrap: 'wrap',
        gap: '10px',
        fontSize: '13px',
        color: 'var(--text-muted)',
      }}
    >
      <span>
        Page <strong>{page + 1}</strong> of <strong>{Math.max(1, totalPages)}</strong> ({totalElements} {label})
      </span>
      <div style={{ display: 'flex', gap: '8px' }}>
        <button
          type="button"
          className="btn btn-secondary btn-xs"
          disabled={page <= 0}
          onClick={() => onPageChange(Math.max(0, page - 1))}
        >
          ← Previous
        </button>
        <button
          type="button"
          className="btn btn-secondary btn-xs"
          disabled={page + 1 >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Next →
        </button>
      </div>
    </div>
  );
}
