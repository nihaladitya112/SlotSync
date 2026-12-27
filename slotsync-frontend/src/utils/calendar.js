function pad(n) {
  return String(n).padStart(2, '0');
}

function toIcsUtc(isoString) {
  const d = new Date(isoString);
  return (
    d.getUTCFullYear() +
    pad(d.getUTCMonth() + 1) +
    pad(d.getUTCDate()) +
    'T' +
    pad(d.getUTCHours()) +
    pad(d.getUTCMinutes()) +
    pad(d.getUTCSeconds()) +
    'Z'
  );
}

function escapeIcs(text = '') {
  return String(text)
    .replace(/\\/g, '\\\\')
    .replace(/;/g, '\\;')
    .replace(/,/g, '\\,')
    .replace(/\r?\n/g, '\\n');
}

export function downloadAppointmentIcs(appointment) {
  const uid = `${appointment.referenceCode || appointment.id}@slotsync.local`;
  const summary = `Appointment with ${appointment.providerName}${appointment.specialization ? ` (${appointment.specialization})` : ''}`;
  const descriptionLines = [
    `Booking Reference: ${appointment.referenceCode || `#${appointment.id}`}`,
    appointment.reasonForVisit ? `Reason: ${appointment.reasonForVisit}` : null,
    appointment.notes ? `Notes: ${appointment.notes}` : null,
    `Consultation Fee: INR ${Number(appointment.consultationFee || 0).toFixed(2)}`,
    'Booked via SlotSync',
  ].filter(Boolean);

  const ics = [
    'BEGIN:VCALENDAR',
    'VERSION:2.0',
    'PRODID:-//SlotSync//Appointment Booking//EN',
    'CALSCALE:GREGORIAN',
    'METHOD:PUBLISH',
    'BEGIN:VEVENT',
    `UID:${uid}`,
    `DTSTAMP:${toIcsUtc(new Date().toISOString())}`,
    `DTSTART:${toIcsUtc(appointment.slotStartTime)}`,
    `DTEND:${toIcsUtc(appointment.slotEndTime)}`,
    `SUMMARY:${escapeIcs(summary)}`,
    `DESCRIPTION:${escapeIcs(descriptionLines.join('\n'))}`,
    'STATUS:CONFIRMED',
    'END:VEVENT',
    'END:VCALENDAR',
  ].join('\r\n');

  const blob = new Blob([ics], { type: 'text/calendar;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `slotsync-${appointment.referenceCode || appointment.id}.ics`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function dayKey(isoString) {
  const d = new Date(isoString);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function groupSlotsByDay(slots) {
  const map = new Map();
  for (const s of slots) {
    const key = dayKey(s.startTime);
    if (!map.has(key)) {
      map.set(key, {
        key,
        date: new Date(s.startTime),
        slots: [],
      });
    }
    map.get(key).slots.push(s);
  }
  return Array.from(map.values()).sort((a, b) => a.date - b.date);
}

export function bucketSlotsByPeriod(slots) {
  const buckets = {
    Morning: [],
    Afternoon: [],
    Evening: [],
  };
  for (const s of slots) {
    const hour = new Date(s.startTime).getHours();
    if (hour < 12) buckets.Morning.push(s);
    else if (hour < 17) buckets.Afternoon.push(s);
    else buckets.Evening.push(s);
  }
  return buckets;
}

export function getInitials(name = '') {
  return name
    .replace(/^Dr\.?\s*/i, '')
    .trim()
    .split(/\s+/)
    .slice(0, 2)
    .map((part) => part[0]?.toUpperCase() || '')
    .join('') || 'S';
}

const AVATAR_GRADIENTS = [
  'linear-gradient(135deg, #0f766e, #14b8a6)',
  'linear-gradient(135deg, #2563eb, #60a5fa)',
  'linear-gradient(135deg, #7c3aed, #a78bfa)',
  'linear-gradient(135deg, #d97706, #fbbf24)',
  'linear-gradient(135deg, #db2777, #f472b6)',
  'linear-gradient(135deg, #059669, #34d399)',
];

export function getAvatarGradient(seed = 0) {
  const idx = Math.abs(Number(seed) || 0) % AVATAR_GRADIENTS.length;
  return AVATAR_GRADIENTS[idx];
}
