import React from 'react';
import { formatViews, formatDuration } from '../utils/formatters';

export default function CourseCard({ course, onWatch, onSave, badgeText, badgeTone = 'secondary' }) {
  const handleSave = (e) => {
    e.stopPropagation();
    if (onSave) onSave(course);
  };

  const handleWatch = () => {
    if (onWatch) onWatch(course);
  };

  const toneClass =
    badgeTone === 'success'
      ? 'text-success'
      : badgeTone === 'muted'
      ? 'text-on-surface-variant'
      : 'text-secondary';

  const leftTag = badgeText || course.level || 'Course';

  return (
    <article
      onClick={handleWatch}
      className="group flex flex-col gap-gutter-sm cursor-pointer"
    >
      <div className="relative aspect-video rounded-md overflow-hidden bg-surface-container border border-outline-variant">
        <img
          src={course.thumbnailUrl}
          alt={course.title}
          loading="lazy"
          className="w-full h-full object-cover transition-transform duration-surface-enter ease-surface-enter group-hover:scale-[1.02]"
        />
        {course.durationSeconds ? (
          <span className="absolute bottom-gutter-sm right-gutter-sm px-gutter-sm py-gutter-xs rounded-sm bg-surface/90 text-on-surface font-mono text-mono-sm tabular-nums">
            {formatDuration(course.durationSeconds)}
          </span>
        ) : null}
        <button
          type="button"
          onClick={handleSave}
          title="Save to Playlist"
          aria-label={`Save ${course.title} to playlist`}
          className="absolute top-gutter-sm right-gutter-sm inline-flex items-center gap-gutter-xs px-gutter-sm py-gutter-xs rounded-sm bg-surface/90 border border-outline-variant text-on-surface-variant hover:text-primary hover:border-primary/50 font-label text-label-sm opacity-90 sm:opacity-0 sm:group-hover:opacity-100 transition-opacity duration-state-change"
        >
          <span className="material-symbols-outlined text-body-md" aria-hidden="true">playlist_add</span>
          <span>Save</span>
        </button>
      </div>

      <div className="flex flex-col gap-gutter-xs">
        <div className="flex items-center justify-between gap-gutter-sm">
          <span className={`font-mono text-mono-sm ${toneClass}`}>{leftTag}</span>
          <span className="font-mono text-mono-sm text-on-surface-variant tabular-nums">
            {course.views ? formatViews(course.views) : course.language || ''}
          </span>
        </div>
        <h3 className="font-title text-title-md text-on-surface group-hover:text-primary transition-colors duration-state-change line-clamp-2">
          {course.title}
        </h3>
        <p className="font-body text-body-sm text-on-surface-variant truncate">
          {course.channelTitle}
          {course.level ? ` • ${course.level}` : ''}
        </p>
        {course.aiReason && (
          <p className="font-body text-body-sm text-on-surface-variant/80 line-clamp-2 pt-gutter-xs">
            {course.aiReason}
          </p>
        )}
      </div>
    </article>
  );
}
