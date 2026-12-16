import { useEffect, useState } from "react";

export function IncidentSkeleton() {
  return (
    <div className="incident-skeleton" role="status">
      <span className="visually-hidden">Loading incidents</span>
      {[0, 1, 2].map((row) => (
        <div className="skeleton-row" key={row} aria-hidden="true">
          <span />
          <span />
        </div>
      ))}
    </div>
  );
}

export function FeedbackToast({ message, celebrate, onDismiss }) {
  const [closing, setClosing] = useState(false);

  useEffect(() => {
    const timer = window.setTimeout(() => setClosing(true), 4800);
    return () => window.clearTimeout(timer);
  }, []);

  useEffect(() => {
    if (!closing) return;
    const timer = window.setTimeout(onDismiss, 180);
    return () => window.clearTimeout(timer);
  }, [closing, onDismiss]);

  return (
    <div className="feedback-toast" data-closing={closing}>
      <span className="feedback-check" aria-hidden="true">
        {celebrate && (
          <span className="feedback-sparks">
            <i /><i /><i /><i /><i />
          </span>
        )}
      </span>
      <span role="status">{message}</span>
      <button type="button" aria-label="Dismiss notification" onClick={() => setClosing(true)}>×</button>
    </div>
  );
}
