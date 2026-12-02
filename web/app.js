/* Jikan · School Scheduler — web edition (no backend, data lives in the browser) */
(() => {
  'use strict';

  /* ======================= Utilities ======================= */
  const $ = (s, r = document) => r.querySelector(s);
  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const DAYS = ['', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
  const DAY_SHORT = ['', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
  const ROOM_TYPES = ['LECTURE', 'LAB'];
  const PALETTE = ['#6366f1', '#0ea5e9', '#10b981', '#f59e0b', '#ef4444', '#ec4899', '#8b5cf6', '#14b8a6', '#f97316', '#64748b'];
  const START_MIN = 7 * 60, END_MIN = 20 * 60, ROW_H = 30;

  const ICONS = {
    dashboard: '<rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/>',
    calendar: '<rect x="3" y="4.5" width="18" height="16.5" rx="3"/><path d="M3 10h18M8 2.5v4M16 2.5v4"/>',
    room: '<path d="M4 21V7l8-4 8 4v14"/><path d="M9 21v-6h6v6M3 21h18"/>',
    book: '<path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v16H6.5A2.5 2.5 0 0 0 4 21.5z"/><path d="M4 19V5.5"/>',
    layers: '<path d="m12 3 9 5-9 5-9-5z"/><path d="m3 13 9 5 9-5"/>',
    students: '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20c.6-3.6 3.2-5.5 6.5-5.5s5.9 1.9 6.5 5.5"/><path d="M16 4.6a3.4 3.4 0 0 1 0 6.3M18.5 14.8c1.7.7 2.7 2.5 3 5.2"/>',
    user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c.7-4 3.7-6 8-6s7.3 2 8 6"/>',
    shield: '<path d="M12 3 4 6v6c0 4.5 3.2 8 8 9 4.8-1 8-4.5 8-9V6z"/><path d="m9 12 2 2 4-4"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    edit: '<path d="M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16z"/><path d="m13.5 6.5 4 4"/>',
    trash: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
    download: '<path d="M12 4v11M7 11l5 5 5-5M4 20h16"/>',
    upload: '<path d="M12 16V5M7 9l5-5 5 5M4 20h16"/>',
    moon: '<path d="M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5z"/>',
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
    logout: '<path d="M9 4H5a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h4M16 8l4 4-4 4M20 12H9"/>',
    menu: '<path d="M4 7h16M4 12h16M4 17h16"/>',
    x: '<path d="M6 6l12 12M18 6 6 18"/>',
    refresh: '<path d="M20 11a8 8 0 0 0-14.5-4M4 4v4h4M4 13a8 8 0 0 0 14.5 4M20 20v-4h-4"/>',
    inbox: '<path d="M3 13h5l1.5 3h5L16 13h5"/><path d="M5.5 5h13L21 13v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-6z"/>',
  };
  const icon = (n) => `<svg class="i" viewBox="0 0 24 24" aria-hidden="true">${ICONS[n] || ''}</svg>`;

  const hash = (s) => { let h = 0; for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) | 0; return Math.abs(h); };
  const colorFor = (s) => PALETTE[hash(String(s)) % PALETTE.length];
  const initials = (n) => {
    const t = String(n || '?').replace(/[,.]/g, ' ').split(/\s+/).filter(Boolean);
    return ((t[0]?.[0] || '') + (t[1]?.[0] || '')).toUpperCase() || '?';
  };
  const fmtTime = (m) => { const h = Math.floor(m / 60), mm = m % 60, ap = h >= 12 ? 'PM' : 'AM'; return `${((h + 11) % 12) + 1}:${String(mm).padStart(2, '0')} ${ap}`; };
  const toHHMM = (m) => `${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
  const fromHHMM = (s) => { const [h, m] = s.split(':').map(Number); return h * 60 + m; };
  const parseClock = (t) => { const m = /(\d{1,2}):(\d{2})\s*(AM|PM)/i.exec(t); if (!m) return 0; let h = +m[1] % 12; if (m[3].toUpperCase() === 'PM') h += 12; return h * 60 + +m[2]; };
  const DAY_CODE = { M: 1, T: 2, W: 3, Th: 4, F: 5, S: 6 };

  async function sha(text) {
    try {
      const buf = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(text));
      return [...new Uint8Array(buf)].map((b) => b.toString(16).padStart(2, '0')).join('');
    } catch { return 'plain:' + text; }
  }

  function toast(msg) {
    const el = document.createElement('div');
    el.className = 'toast'; el.textContent = msg;
    $('#toasts').append(el);
    setTimeout(() => el.remove(), 2600);
  }

  /* ======================= Data store ======================= */
  const KEY = 'jikan.v1';
  let db;

  const MODULES = [
    { key: 'dashboard', label: 'Dashboard', icon: 'dashboard' },
    { key: 'scheduling', label: 'Scheduling', icon: 'calendar' },
    { key: 'students', label: 'Students', icon: 'students' },
    { key: 'sections', label: 'Sections', icon: 'layers' },
    { key: 'courses', label: 'Courses', icon: 'book' },
    { key: 'classrooms', label: 'Classrooms', icon: 'room' },
    { key: 'users', label: 'Users', icon: 'user' },
    { key: 'roles', label: 'Roles', icon: 'shield' },
  ];

  async function buildSeed() {
    const S = window.SEED;
    const next = (arr) => arr.length + 1;
    const d = { roles: [], users: [], sections: [], students: [], classrooms: [], courses: [], schedules: [] };
    d.roles.push({ id: 1, name: 'Admin', description: 'Full system access', modules: MODULES.map((m) => m.key), canEdit: true });
    d.roles.push({ id: 2, name: 'Teacher', description: 'Browse everything, no editing', modules: ['dashboard', 'scheduling', 'students', 'sections', 'courses', 'classrooms'], canEdit: false });
    d.users.push({ id: 1, username: 'admin', displayName: 'Administrator', roleId: 1, active: true, pw: await sha('admin') });
    for (const i of S.instructors) d.users.push({ id: next(d.users), username: i.username, displayName: i.name, roleId: 2, active: true, pw: await sha(i.username) });
    for (const r of S.classrooms) d.classrooms.push({ id: next(d.classrooms), name: r.name, capacity: r.capacity, roomType: r.roomType });
    for (const s of S.sections) {
      const sec = { id: next(d.sections), name: s.name, yearLevel: s.yearLevel, semester: s.semester };
      d.sections.push(sec);
      for (const st of s.students || []) d.students.push({ id: next(d.students), studentId: st.studentId, name: st.name, yearLevel: s.yearLevel, sectionId: sec.id });
    }
    const byName = (arr, k, v) => arr.find((x) => x[k] === v);
    for (const c of S.courses) {
      const course = { id: next(d.courses), name: c.name, size: c.size, color: c.color, instructorId: byName(d.users, 'displayName', c.instructor)?.id ?? null, requiredRoomType: '' };
      d.courses.push(course);
      for (const sc of c.schedules || []) {
        const [a, b] = sc.time.split('-').map((x) => parseClock(x.trim()));
        const room = byName(d.classrooms, 'name', sc.room), sec = byName(d.sections, 'name', sc.section);
        for (const code of sc.days.match(/Th|M|T|W|F|S/g) || [])
          d.schedules.push({ id: next(d.schedules), courseId: course.id, sectionId: sec?.id ?? null, classroomId: room?.id, day: DAY_CODE[code], start: a, end: b });
      }
    }
    return d;
  }
  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(db)); } catch {} };
  async function loadDb() {
    try { const raw = localStorage.getItem(KEY); if (raw) { db = JSON.parse(raw); return; } } catch {}
    db = await buildSeed(); save();
  }
  const nextId = (arr) => arr.reduce((m, x) => Math.max(m, x.id), 0) + 1;
  const by = (arr, id) => arr.find((x) => x.id === id);

  /* ======================= Session / permissions ======================= */
  let session = null;
  try { session = JSON.parse(sessionStorage.getItem('jikan.session') || 'null'); } catch {}
  const me = () => session && by(db.users, session.userId);
  const myRole = () => by(db.roles, me()?.roleId);
  const canView = (m) => !!myRole()?.modules.includes(m);
  const canEdit = () => !!myRole()?.canEdit;
  const setSession = (s) => { session = s; try { s ? sessionStorage.setItem('jikan.session', JSON.stringify(s)) : sessionStorage.removeItem('jikan.session'); } catch {} };

  /* ======================= Conflict validation (port of ScheduleService) ======================= */
  const overlaps = (a1, b1, a2, b2) => a1 < b2 && a2 < b1;
  function validate({ courseId, sectionId, classroomId, day, start, end, excludeId }) {
    const course = by(db.courses, courseId), room = by(db.classrooms, classroomId);
    if (!course || !room) return 'Pick a course and a classroom.';
    if (end <= start) return 'End time must be after the start time.';
    if (start < START_MIN || end > END_MIN) return `Classes must be between ${fmtTime(START_MIN)} and ${fmtTime(END_MIN)}.`;
    if (course.size > room.capacity) return `${room.name} seats ${room.capacity}, but ${course.name} has ${course.size} students.`;
    if (course.requiredRoomType && course.requiredRoomType !== room.roomType) return `${course.name} needs a ${course.requiredRoomType.toLowerCase()} room.`;
    const others = db.schedules.filter((s) => s.id !== excludeId && s.day === day && overlaps(s.start, s.end, start, end));
    const hit = others.find((s) => s.classroomId === classroomId);
    if (hit) return `${room.name} is already booked ${fmtTime(hit.start)}–${fmtTime(hit.end)} (${by(db.courses, hit.courseId)?.name}).`;
    if (sectionId) { const h = others.find((s) => s.sectionId === sectionId); if (h) return `${by(db.sections, sectionId).name} already has ${by(db.courses, h.courseId)?.name} at that time.`; }
    if (course.instructorId) { const h = others.find((s) => by(db.courses, s.courseId)?.instructorId === course.instructorId); if (h) return `${by(db.users, course.instructorId).displayName} is teaching ${by(db.courses, h.courseId)?.name} at that time.`; }
    return null;
  }

  /* ======================= Modal helpers ======================= */
  function openModal({ title, body, foot, onMount }) {
    const ov = document.createElement('div');
    ov.className = 'overlay';
    ov.innerHTML = `<div class="modal" role="dialog" aria-modal="true" aria-label="${esc(title)}">
      <div class="modal-head"><h2>${esc(title)}</h2><button class="btn ghost icon" data-close aria-label="Close">${icon('x')}</button></div>
      <form class="modal-form" novalidate><div class="modal-body">${body}</div><div class="modal-foot">${foot}</div></form></div>`;
    const close = () => ov.remove();
    ov.addEventListener('mousedown', (e) => { if (e.target === ov) close(); });
    ov.querySelector('[data-close]').onclick = close;
    ov.addEventListener('keydown', (e) => { if (e.key === 'Escape') close(); });
    document.body.append(ov);
    const first = ov.querySelector('input:not([type=hidden]), select'); first?.focus();
    onMount?.(ov, close);
    return { ov, close };
  }
  const confirmBox = (title, text, okLabel = 'Delete') => new Promise((res) => {
    const { ov, close } = openModal({ title, body: `<p class="full muted" style="margin:0">${esc(text)}</p>`, foot: `<button type="button" class="btn" data-no>Cancel</button><button type="submit" class="btn danger solid">${esc(okLabel)}</button>` });
    ov.querySelector('[data-no]').onclick = () => { close(); res(false); };
    ov.querySelector('[data-close]').onclick = () => { close(); res(false); };
    ov.querySelector('form').onsubmit = (e) => { e.preventDefault(); close(); res(true); };
  });

  /* ======================= Generic CRUD pages ======================= */
  const optionsOf = (arr, label) => arr.map((x) => ({ value: x.id, label: label(x) }));
  const ENTITIES = {
    students: {
      title: 'Students', sub: 'Everyone enrolled, searchable and filterable by section.', singular: 'student', coll: 'students', empty: 'No students yet',
      search: (r) => `${r.name} ${r.studentId}`,
      filter: () => ({ key: 'sectionId', label: 'All sections', options: optionsOf(db.sections, (s) => s.name) }),
      fields: () => [
        { key: 'name', label: 'Full name', required: true, full: true, ph: 'LASTNAME, FIRSTNAME M.' },
        { key: 'studentId', label: 'Student ID', required: true, ph: '2025-001' },
        { key: 'yearLevel', label: 'Year level', type: 'select', options: [1, 2, 3, 4].map((n) => ({ value: n, label: `Year ${n}` })), num: true },
        { key: 'sectionId', label: 'Section', type: 'select', options: [{ value: '', label: '— None —' }, ...optionsOf(db.sections, (s) => s.name)], num: true, full: true, nullable: true },
      ],
      cols: [
        { h: 'Student', r: (r) => `<div class="person"><span class="avatar" style="background:${colorFor(r.name)}">${esc(initials(r.name))}</span><div><b>${esc(r.name)}</b><small class="mono">${esc(r.studentId)}</small></div></div>` },
        { h: 'Section', r: (r) => (by(db.sections, r.sectionId) ? `<span class="chip accent">${esc(by(db.sections, r.sectionId).name)}</span>` : '<span class="muted">—</span>') },
        { h: 'Year', r: (r) => `Year ${r.yearLevel ?? '—'}` },
      ],
      defaults: () => ({ yearLevel: 1, sectionId: null }),
      validate: (v, id) => (db.students.some((s) => s.id !== id && v.studentId && s.studentId === v.studentId) ? 'That student ID is already in use.' : null),
      csv: ['studentId', 'name', 'yearLevel', 'sectionName'],
    },
    sections: {
      title: 'Sections', sub: 'Class groups that students and schedules belong to.', singular: 'section', coll: 'sections', empty: 'No sections yet',
      search: (r) => r.name,
      fields: () => [
        { key: 'name', label: 'Section name', required: true, full: true, ph: 'BSIT-301' },
        { key: 'yearLevel', label: 'Year level', type: 'select', options: [1, 2, 3, 4].map((n) => ({ value: n, label: `Year ${n}` })), num: true },
        { key: 'semester', label: 'Semester', type: 'select', options: [1, 2].map((n) => ({ value: n, label: `Semester ${n}` })), num: true },
      ],
      cols: [
        { h: 'Section', r: (r) => `<b>${esc(r.name)}</b>` },
        { h: 'Year', r: (r) => `Year ${r.yearLevel}` },
        { h: 'Semester', r: (r) => `Semester ${r.semester}` },
        { h: 'Students', num: true, r: (r) => db.students.filter((s) => s.sectionId === r.id).length },
        { h: 'Classes', num: true, r: (r) => db.schedules.filter((s) => s.sectionId === r.id).length },
      ],
      defaults: () => ({ yearLevel: 1, semester: 1 }),
      validate: (v, id) => (db.sections.some((s) => s.id !== id && s.name.toLowerCase() === v.name.toLowerCase()) ? 'A section with that name already exists.' : null),
      onDelete: (id) => { db.schedules = db.schedules.filter((s) => s.sectionId !== id); db.students.forEach((s) => { if (s.sectionId === id) s.sectionId = null; }); },
    },
    courses: {
      title: 'Courses', sub: 'Subjects, their instructors and room requirements.', singular: 'course', coll: 'courses', empty: 'No courses yet',
      search: (r) => `${r.name} ${by(db.users, r.instructorId)?.displayName || ''}`,
      fields: () => [
        { key: 'name', label: 'Course name', required: true, full: true, ph: 'Object-Oriented Programming' },
        { key: 'size', label: 'Class size', type: 'number', required: true, min: 1, num: true },
        { key: 'color', label: 'Color', type: 'color' },
        { key: 'instructorId', label: 'Instructor', type: 'select', num: true, nullable: true, full: true, options: [{ value: '', label: '— Unassigned —' }, ...optionsOf(db.users.filter((u) => by(db.roles, u.roleId)?.name === 'Teacher'), (u) => u.displayName)] },
        { key: 'requiredRoomType', label: 'Required room type', type: 'select', full: true, options: [{ value: '', label: 'Any room' }, ...ROOM_TYPES.map((t) => ({ value: t, label: t[0] + t.slice(1).toLowerCase() }))] },
      ],
      cols: [
        { h: 'Course', r: (r) => `<div class="person"><span class="dot" style="background:${esc(r.color)}"></span><b>${esc(r.name)}</b></div>` },
        { h: 'Instructor', r: (r) => esc(by(db.users, r.instructorId)?.displayName || '—') },
        { h: 'Size', num: true, r: (r) => r.size },
        { h: 'Room', r: (r) => (r.requiredRoomType ? `<span class="chip">${esc(r.requiredRoomType.toLowerCase())}</span>` : '<span class="muted">any</span>') },
        { h: 'Meetings', num: true, r: (r) => db.schedules.filter((s) => s.courseId === r.id).length },
      ],
      defaults: () => ({ size: 40, color: PALETTE[db.courses.length % PALETTE.length], instructorId: null, requiredRoomType: '' }),
      validate: (v, id) => (db.courses.some((s) => s.id !== id && s.name.toLowerCase() === v.name.toLowerCase()) ? 'A course with that name already exists.' : null),
      onDelete: (id) => { db.schedules = db.schedules.filter((s) => s.courseId !== id); },
    },
    classrooms: {
      title: 'Classrooms', sub: 'Rooms, capacity and how busy they are this week.', singular: 'classroom', coll: 'classrooms', empty: 'No classrooms yet',
      search: (r) => r.name,
      fields: () => [
        { key: 'name', label: 'Room name', required: true, ph: 'COMLAB1' },
        { key: 'capacity', label: 'Capacity', type: 'number', required: true, min: 1, num: true },
        { key: 'roomType', label: 'Type', type: 'select', full: true, options: ROOM_TYPES.map((t) => ({ value: t, label: t[0] + t.slice(1).toLowerCase() })) },
      ],
      cols: [
        { h: 'Room', r: (r) => `<b>${esc(r.name)}</b>` },
        { h: 'Type', r: (r) => `<span class="chip ${r.roomType === 'LAB' ? 'accent' : ''}">${esc(r.roomType.toLowerCase())}</span>` },
        { h: 'Capacity', num: true, r: (r) => r.capacity },
        { h: 'Weekly use', r: (r) => { const hrs = db.schedules.filter((s) => s.classroomId === r.id).reduce((a, s) => a + (s.end - s.start) / 60, 0); const p = Math.min(100, Math.round((hrs / 60) * 100)); return `<div style="display:flex;align-items:center;gap:10px;min-width:150px"><div class="bar" style="flex:1"><i style="width:${p}%"></i></div><small class="muted">${hrs.toFixed(1)}h</small></div>`; } },
      ],
      defaults: () => ({ capacity: 40, roomType: 'LECTURE' }),
      validate: (v, id) => (db.classrooms.some((s) => s.id !== id && s.name.toLowerCase() === v.name.toLowerCase()) ? 'A room with that name already exists.' : null),
      onDelete: (id) => { db.schedules = db.schedules.filter((s) => s.classroomId !== id); },
    },
    users: {
      title: 'Users', sub: 'Accounts that can sign in, including instructors.', singular: 'user', coll: 'users', empty: 'No users yet',
      search: (r) => `${r.displayName} ${r.username}`,
      fields: (item) => [
        { key: 'displayName', label: 'Display name', required: true, full: true },
        { key: 'username', label: 'Username', required: true },
        { key: 'roleId', label: 'Role', type: 'select', num: true, options: optionsOf(db.roles, (r) => r.name) },
        { key: 'password', label: item ? 'New password (optional)' : 'Password', type: 'password', required: !item, full: true, transient: true },
        { key: 'active', label: 'Account is active', type: 'checkbox', full: true },
      ],
      cols: [
        { h: 'User', r: (r) => `<div class="person"><span class="avatar" style="background:${colorFor(r.displayName)}">${esc(initials(r.displayName))}</span><div><b>${esc(r.displayName)}</b><small class="mono">@${esc(r.username)}</small></div></div>` },
        { h: 'Role', r: (r) => `<span class="chip accent">${esc(by(db.roles, r.roleId)?.name || '—')}</span>` },
        { h: 'Status', r: (r) => (r.active ? '<span class="chip ok">Active</span>' : '<span class="chip off">Disabled</span>') },
      ],
      defaults: () => ({ roleId: 2, active: true }),
      validate: (v, id) => (db.users.some((s) => s.id !== id && s.username.toLowerCase() === v.username.toLowerCase()) ? 'That username is taken.' : null),
      beforeDelete: (id) => (id === session.userId ? 'You cannot delete the account you are signed in with.' : id === 1 ? 'The built-in admin account cannot be deleted.' : null),
      onDelete: (id) => { db.courses.forEach((c) => { if (c.instructorId === id) c.instructorId = null; }); },
      afterSave: async (item, v) => { if (v.password) item.pw = await sha(v.password); else if (!item.pw) item.pw = await sha(item.username); },
    },
    roles: {
      title: 'Roles', sub: 'Decide which pages each role can open, and whether it can edit.', singular: 'role', coll: 'roles', empty: 'No roles yet',
      search: (r) => r.name,
      fields: () => [
        { key: 'name', label: 'Role name', required: true, full: true },
        { key: 'description', label: 'Description', full: true },
        { key: 'canEdit', label: 'Can add, edit and delete records', type: 'checkbox', full: true },
        { key: 'modules', label: 'Pages this role can open', type: 'modules', full: true },
      ],
      cols: [
        { h: 'Role', r: (r) => `<b>${esc(r.name)}</b><br><small class="muted">${esc(r.description || '')}</small>` },
        { h: 'Access', r: (r) => `<span class="chip">${r.modules.length} of ${MODULES.length} pages</span> ${r.canEdit ? '<span class="chip ok">can edit</span>' : '<span class="chip">read-only</span>'}` },
        { h: 'Users', num: true, r: (r) => db.users.filter((u) => u.roleId === r.id).length },
      ],
      defaults: () => ({ canEdit: false, modules: ['dashboard'] }),
      validate: (v, id) => (db.roles.some((s) => s.id !== id && s.name.toLowerCase() === v.name.toLowerCase()) ? 'A role with that name already exists.' : null),
      beforeDelete: (id) => (id === 1 ? 'The Admin role cannot be deleted.' : db.users.some((u) => u.roleId === id) ? 'Reassign the users with this role first.' : null),
    },
  };

  function fieldHtml(f, val) {
    const cls = f.full ? 'field full' : 'field';
    const id = `f_${f.key}`;
    let ctl;
    if (f.type === 'select') ctl = `<select class="input" id="${id}" name="${f.key}">${f.options.map((o) => `<option value="${esc(o.value)}" ${String(o.value) === String(val ?? '') ? 'selected' : ''}>${esc(o.label)}</option>`).join('')}</select>`;
    else if (f.type === 'checkbox') return `<label class="check ${f.full ? 'full' : ''}"><input type="checkbox" name="${f.key}" ${val ? 'checked' : ''}/> <span>${esc(f.label)}</span></label>`;
    else if (f.type === 'color') ctl = `<input class="input" style="padding:4px;height:42px" type="color" id="${id}" name="${f.key}" value="${esc(val || '#6366f1')}"/>`;
    else if (f.type === 'modules') ctl = `<div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">${MODULES.map((m) => `<label class="check"><input type="checkbox" name="mod_${m.key}" ${(val || []).includes(m.key) ? 'checked' : ''}/> <span>${esc(m.label)}</span></label>`).join('')}</div>`;
    else ctl = `<input class="input" id="${id}" name="${f.key}" type="${f.type || 'text'}" value="${esc(val ?? '')}" placeholder="${esc(f.ph || '')}" ${f.min ? `min="${f.min}"` : ''} autocomplete="off"/>`;
    return `<div class="${cls}"><label for="${id}">${esc(f.label)}</label>${ctl}</div>`;
  }

  function openEntityForm(key, item) {
    const E = ENTITIES[key];
    const fields = E.fields(item);
    const data = item ? { ...item } : E.defaults();
    const { ov, close } = openModal({
      title: `${item ? 'Edit' : 'Add'} ${E.singular}`,
      body: fields.map((f) => fieldHtml(f, data[f.key])).join('') + '<div class="error-box" hidden></div>',
      foot: `<button type="button" class="btn" data-close2>Cancel</button><button type="submit" class="btn primary">${item ? 'Save changes' : `Add ${E.singular}`}</button>`,
    });
    ov.querySelector('[data-close2]').onclick = close;
    const err = ov.querySelector('.error-box');
    ov.querySelector('form').onsubmit = async (e) => {
      e.preventDefault();
      const fd = new FormData(e.target), v = {};
      for (const f of fields) {
        if (f.type === 'checkbox') { v[f.key] = fd.has(f.key); continue; }
        if (f.type === 'modules') { v[f.key] = MODULES.filter((m) => fd.has(`mod_${m.key}`)).map((m) => m.key); continue; }
        let x = String(fd.get(f.key) ?? '').trim();
        if (f.required && !x) { err.hidden = false; err.textContent = `${f.label} is required.`; return; }
        if (f.num) x = x === '' ? (f.nullable ? null : 0) : Number(x);
        v[f.key] = x;
      }
      const msg = E.validate?.(v, item?.id);
      if (msg) { err.hidden = false; err.textContent = msg; return; }
      let rec = item;
      if (!rec) { rec = { id: nextId(db[E.coll]) }; db[E.coll].push(rec); }
      for (const f of fields) if (!f.transient) rec[f.key] = v[f.key];
      if (key === 'roles' && rec.id === 1) { rec.modules = MODULES.map((m) => m.key); rec.canEdit = true; }
      if (key === 'students' && v.sectionId == null) rec.sectionId = null;
      await E.afterSave?.(rec, v);
      save(); close(); toast(`${E.singular[0].toUpperCase() + E.singular.slice(1)} ${item ? 'updated' : 'added'}`); render();
    };
  }

  async function deleteEntity(key, id) {
    const E = ENTITIES[key], rec = by(db[E.coll], id);
    const block = E.beforeDelete?.(id);
    if (block) return toast(block);
    if (!(await confirmBox(`Delete ${E.singular}?`, `“${rec.name || rec.displayName}” will be removed${['sections', 'courses', 'classrooms'].includes(key) ? ', along with its scheduled classes' : ''}. This can’t be undone.`))) return;
    E.onDelete?.(id);
    db[E.coll] = db[E.coll].filter((x) => x.id !== id);
    save(); toast(`${E.singular[0].toUpperCase() + E.singular.slice(1)} deleted`); render();
  }

  /* ---------- CSV (students) ---------- */
  function exportCsv() {
    const rows = [['studentId', 'name', 'yearLevel', 'section']].concat(db.students.map((s) => [s.studentId, s.name, s.yearLevel, by(db.sections, s.sectionId)?.name || '']));
    const csv = rows.map((r) => r.map((c) => `"${String(c ?? '').replace(/"/g, '""')}"`).join(',')).join('\n');
    const a = Object.assign(document.createElement('a'), { href: URL.createObjectURL(new Blob([csv], { type: 'text/csv' })), download: 'students.csv' });
    a.click(); URL.revokeObjectURL(a.href);
  }
  function parseCsv(text) {
    const rows = []; let row = [], cur = '', q = false;
    for (let i = 0; i < text.length; i++) {
      const c = text[i];
      if (q) { if (c === '"') { if (text[i + 1] === '"') { cur += '"'; i++; } else q = false; } else cur += c; }
      else if (c === '"') q = true;
      else if (c === ',') { row.push(cur); cur = ''; }
      else if (c === '\n' || c === '\r') { if (c === '\r' && text[i + 1] === '\n') i++; row.push(cur); rows.push(row); row = []; cur = ''; }
      else cur += c;
    }
    if (cur || row.length) { row.push(cur); rows.push(row); }
    return rows.filter((r) => r.some((c) => c.trim()));
  }
  function importCsv(file) {
    const rd = new FileReader();
    rd.onload = () => {
      const rows = parseCsv(String(rd.result)); if (!rows.length) return toast('That file is empty.');
      const head = rows[0].map((h) => h.trim().toLowerCase());
      const idx = (n) => head.indexOf(n);
      const body = idx('name') >= 0 ? rows.slice(1) : rows;
      const col = idx('name') >= 0 ? { id: idx('studentid'), name: idx('name'), yr: idx('yearlevel'), sec: Math.max(idx('section'), idx('sectionname')) } : { id: 0, name: 1, yr: 2, sec: 3 };
      let added = 0, skipped = 0;
      for (const r of body) {
        const name = (r[col.name] || '').trim(), sid = (r[col.id] || '').trim();
        if (!name || (sid && db.students.some((s) => s.studentId === sid))) { skipped++; continue; }
        const sec = db.sections.find((s) => s.name.toLowerCase() === (r[col.sec] || '').trim().toLowerCase());
        db.students.push({ id: nextId(db.students), studentId: sid, name, yearLevel: Number(r[col.yr]) || sec?.yearLevel || 1, sectionId: sec?.id ?? null }); added++;
      }
      save(); toast(`Imported ${added} student${added === 1 ? '' : 's'}${skipped ? `, skipped ${skipped}` : ''}`); render();
    };
    rd.readAsText(file);
  }

  /* ======================= Views ======================= */
  const state = { q: {}, f: {}, tt: { section: '', room: '', teacher: '' } };

  function pageHead(title, sub, actions = '') { return `<div class="page-head"><div><h1>${esc(title)}</h1><p>${esc(sub)}</p></div><div class="actions">${actions}</div></div>`; }

  function viewDashboard() {
    const today = ((new Date().getDay() + 6) % 7) + 1; // Mon=1
    const todays = db.schedules.filter((s) => s.day === today).sort((a, b) => a.start - b.start);
    const teachers = db.users.filter((u) => by(db.roles, u.roleId)?.name === 'Teacher').length;
    const rooms = db.classrooms.map((r) => ({ r, hrs: db.schedules.filter((s) => s.classroomId === r.id).reduce((a, s) => a + (s.end - s.start) / 60, 0) })).sort((a, b) => b.hrs - a.hrs).slice(0, 5);
    const recent = [...db.students].sort((a, b) => b.id - a.id).slice(0, 5);
    const stat = (cls, ic, n, l) => `<div class="card stat ${cls}"><span class="ico">${icon(ic)}</span><div><div class="num">${n}</div><div class="lbl">${l}</div></div></div>`;
    const dayRows = (list) => list.length ? list.map((s) => { const c = by(db.courses, s.courseId); return `<div class="row-item"><span class="swatch" style="background:${esc(c?.color)}"></span><div class="grow"><b>${esc(c?.name)}</b><small>${esc(by(db.sections, s.sectionId)?.name || 'All sections')} · Room ${esc(by(db.classrooms, s.classroomId)?.name)}</small></div><span class="chip">${fmtTime(s.start)}</span></div>`; }).join('') : `<div class="empty">${icon('inbox')}<b>Nothing scheduled</b>No classes on ${DAYS[today] || 'Sunday'}.</div>`;
    return `${pageHead('Dashboard', `Welcome back, ${me().displayName.split(',')[0]}. Here’s what’s happening on campus.`)}
      <div class="stats">
        ${stat('', 'students', db.students.length, 'Students enrolled')}
        ${stat('t2', 'layers', db.sections.length, 'Sections')}
        ${stat('t3', 'book', db.courses.length, 'Courses · ' + teachers + ' instructors')}
        ${stat('t4', 'calendar', db.schedules.length, 'Weekly class meetings')}
      </div>
      <div class="grid-2">
        <div class="card card-pad"><div class="card-head"><h3>Today’s classes</h3><small>${DAYS[today] || 'Sunday'}</small></div><div class="list">${today <= 6 ? dayRows(todays.slice(0, 6)) : dayRows([])}</div></div>
        <div style="display:grid;gap:16px;align-content:start">
          <div class="card card-pad"><div class="card-head"><h3>Busiest rooms</h3><small>hours / week</small></div><div class="list">${rooms.map(({ r, hrs }) => `<div class="row-item"><div class="grow"><b>${esc(r.name)}</b><div class="bar" style="margin-top:6px"><i style="width:${Math.min(100, (hrs / 40) * 100)}%"></i></div></div><small class="muted">${hrs.toFixed(1)}h</small></div>`).join('')}</div></div>
          <div class="card card-pad"><div class="card-head"><h3>Recently added students</h3></div><div class="list">${recent.length ? recent.map((s) => `<div class="row-item"><span class="avatar" style="background:${colorFor(s.name)}">${esc(initials(s.name))}</span><div class="grow"><b>${esc(s.name)}</b><small>${esc(by(db.sections, s.sectionId)?.name || 'No section')}</small></div></div>`).join('') : `<div class="empty">${icon('inbox')}<b>No students yet</b></div>`}</div></div>
        </div>
      </div>`;
  }

  function viewEntity(key) {
    const E = ENTITIES[key], edit = canEdit();
    const q = (state.q[key] || '').toLowerCase(), fl = E.filter?.(), fv = state.f[key] || '';
    let rows = db[E.coll].filter((r) => (!q || E.search(r).toLowerCase().includes(q)) && (!fl || !fv || String(r[fl.key]) === fv));
    rows = rows.sort((a, b) => String(a.name || a.displayName).localeCompare(String(b.name || b.displayName)));
    const actions = `<div class="search">${icon('search')}<input class="input" id="q" placeholder="Search ${E.title.toLowerCase()}…" value="${esc(state.q[key] || '')}" /></div>
      ${fl ? `<select class="input" id="flt" style="width:auto"><option value="">${esc(fl.label)}</option>${fl.options.map((o) => `<option value="${o.value}" ${String(o.value) === fv ? 'selected' : ''}>${esc(o.label)}</option>`).join('')}</select>` : ''}
      ${key === 'students' ? `<button class="btn" id="exp">${icon('download')} Export</button>${edit ? `<button class="btn" id="imp">${icon('upload')} Import</button><input type="file" id="impf" accept=".csv" hidden />` : ''}` : ''}
      ${edit ? `<button class="btn primary" id="add">${icon('plus')} Add ${E.singular}</button>` : ''}`;
    return `${pageHead(E.title, E.sub, actions)}
      <div class="card"><div class="table-wrap"><table>
        <thead><tr>${E.cols.map((c) => `<th class="${c.num ? 'num' : ''}">${esc(c.h)}</th>`).join('')}${edit ? '<th></th>' : ''}</tr></thead>
        <tbody>${rows.length ? rows.map((r) => `<tr>${E.cols.map((c) => `<td class="${c.num ? 'num' : ''}">${c.r(r)}</td>`).join('')}${edit ? `<td class="act"><button class="btn ghost sm icon" data-edit="${r.id}" aria-label="Edit">${icon('edit')}</button><button class="btn ghost sm icon danger" data-del="${r.id}" aria-label="Delete">${icon('trash')}</button></td>` : ''}</tr>`).join('') : `<tr><td colspan="${E.cols.length + 1}"><div class="empty">${icon('inbox')}<b>${q || fv ? 'No matches' : E.empty}</b>${q || fv ? 'Try a different search or filter.' : edit ? `Use “Add ${E.singular}” to create one.` : ''}</div></td></tr>`}</tbody>
      </table></div><div class="table-foot">${rows.length} ${rows.length === 1 ? E.singular : E.title.toLowerCase()}${rows.length !== db[E.coll].length ? ` of ${db[E.coll].length}` : ''}</div></div>`;
  }

  function bindEntity(key) {
    const E = ENTITIES[key];
    const q = $('#q'); if (q) q.oninput = () => { state.q[key] = q.value; const pos = q.selectionStart; render(); const n = $('#q'); n.focus(); n.setSelectionRange(pos, pos); };
    const f = $('#flt'); if (f) f.onchange = () => { state.f[key] = f.value; render(); };
    $('#add')?.addEventListener('click', () => openEntityForm(key));
    document.querySelectorAll('[data-edit]').forEach((b) => (b.onclick = () => openEntityForm(key, by(db[E.coll], +b.dataset.edit))));
    document.querySelectorAll('[data-del]').forEach((b) => (b.onclick = () => deleteEntity(key, +b.dataset.del)));
    $('#exp')?.addEventListener('click', exportCsv);
    $('#imp')?.addEventListener('click', () => $('#impf').click());
    $('#impf')?.addEventListener('change', (e) => e.target.files[0] && importCsv(e.target.files[0]));
  }

  /* ---------- Scheduling ---------- */
  function layoutLanes(items) {
    const sorted = [...items].sort((a, b) => a.start - b.start || b.end - a.end), out = [];
    let cluster = [], clusterEnd = 0;
    const flush = () => { const lanes = []; cluster.forEach((it) => { let l = lanes.findIndex((e) => e <= it.start); if (l < 0) { l = lanes.length; lanes.push(0); } lanes[l] = it.end; it.lane = l; }); cluster.forEach((it) => out.push({ ...it, lanes: lanes.length })); cluster = []; };
    for (const it of sorted) { if (cluster.length && it.start >= clusterEnd) flush(); cluster.push({ ...it }); clusterEnd = Math.max(clusterEnd, it.end); }
    if (cluster.length) flush();
    return out;
  }

  function viewScheduling() {
    const t = state.tt, edit = canEdit();
    const teachers = db.users.filter((u) => db.courses.some((c) => c.instructorId === u.id));
    const items = db.schedules.filter((s) => (!t.section || s.sectionId === +t.section) && (!t.room || s.classroomId === +t.room) && (!t.teacher || by(db.courses, s.courseId)?.instructorId === +t.teacher));
    const today = ((new Date().getDay() + 6) % 7) + 1;
    const sel = (id, label, opts, v) => `<div class="field"><label for="${id}">${label}</label><select class="input" id="${id}">${opts}</select></div>`;
    const op = (arr, name, v) => arr.map((x) => `<option value="${x.id}" ${String(x.id) === String(v) ? 'selected' : ''}>${esc(x[name])}</option>`).join('');
    const rowsCount = (END_MIN - START_MIN) / 30;
    const times = Array.from({ length: (END_MIN - START_MIN) / 60 + 1 }, (_, i) => `<span style="top:${i * 2 * ROW_H}px">${fmtTime(START_MIN + i * 60).replace(':00', '')}</span>`).join('');
    const cols = [1, 2, 3, 4, 5, 6].map((d) => {
      const blocks = layoutLanes(items.filter((s) => s.day === d)).map((s) => {
        const c = by(db.courses, s.courseId), top = ((s.start - START_MIN) / 30) * ROW_H, h = ((s.end - s.start) / 30) * ROW_H - 3, w = 100 / s.lanes;
        return `<button class="block" data-sid="${s.id}" style="top:${top}px;height:${h}px;left:calc(${s.lane * w}% + 3px);width:calc(${w}% - 6px);background:${esc(c?.color)}" title="${esc(c?.name)}">
          <b>${esc(c?.name)}</b><span>${fmtTime(s.start)} – ${fmtTime(s.end)}</span><span>${esc(by(db.classrooms, s.classroomId)?.name)} · ${esc(by(db.sections, s.sectionId)?.name || '')}</span></button>`;
      }).join('');
      let now = '';
      if (d === today) { const n = new Date(), m = n.getHours() * 60 + n.getMinutes(); if (m >= START_MIN && m <= END_MIN) now = `<div class="now-line" style="top:${((m - START_MIN) / 30) * ROW_H}px"></div>`; }
      return `<div class="tt-col ${d === today ? 'today' : ''}" data-day="${d}" style="height:${rowsCount * ROW_H}px">${blocks}${now}</div>`;
    }).join('');
    return `${pageHead('Scheduling', edit ? 'Weekly timetable. Click an empty slot to add a class, or a class to edit it.' : 'Weekly timetable.', edit ? `<button class="btn primary" id="addClass">${icon('plus')} Add class</button>` : '')}
      <div class="filters">
        ${sel('fs', 'Section', `<option value="">All sections</option>${op(db.sections, 'name', t.section)}`)}
        ${sel('fr', 'Room', `<option value="">All rooms</option>${op(db.classrooms, 'name', t.room)}`)}
        ${sel('ft', 'Instructor', `<option value="">All instructors</option>${op(teachers, 'displayName', t.teacher)}`)}
      </div>
      <div class="card tt"><div class="tt-grid" style="--rowh:${ROW_H}px">
        <div class="tt-head"></div>${[1, 2, 3, 4, 5, 6].map((d) => `<div class="tt-head ${d === today ? 'today' : ''}">${DAY_SHORT[d]}<small>${items.filter((s) => s.day === d).length} classes</small></div>`).join('')}
        <div class="tt-times" style="height:${rowsCount * ROW_H}px">${times}</div>${cols}
      </div></div>`;
  }

  function bindScheduling() {
    const t = state.tt;
    [['fs', 'section'], ['fr', 'room'], ['ft', 'teacher']].forEach(([id, k]) => { $('#' + id).onchange = (e) => { t[k] = e.target.value; render(); }; });
    $('#addClass')?.addEventListener('click', () => openClassForm());
    document.querySelectorAll('.block').forEach((b) => (b.onclick = (e) => { e.stopPropagation(); canEdit() ? openClassForm({ item: by(db.schedules, +b.dataset.sid) }) : showClass(by(db.schedules, +b.dataset.sid)); }));
    if (canEdit()) document.querySelectorAll('.tt-col').forEach((col) => (col.onclick = (e) => {
      if (e.target !== col) return;
      const y = e.offsetY, m = START_MIN + Math.floor(y / ROW_H) * 30;
      openClassForm({ day: +col.dataset.day, start: m });
    }));
  }

  function showClass(s) {
    const c = by(db.courses, s.courseId);
    const { ov, close } = openModal({ title: c.name, body: `<div class="full list">${[['Day', DAYS[s.day]], ['Time', `${fmtTime(s.start)} – ${fmtTime(s.end)}`], ['Room', by(db.classrooms, s.classroomId)?.name], ['Section', by(db.sections, s.sectionId)?.name || '—'], ['Instructor', by(db.users, c.instructorId)?.displayName || '—']].map(([a, b]) => `<div class="row-item"><span class="muted" style="width:90px">${a}</span><b>${esc(b)}</b></div>`).join('')}</div>`, foot: '<button type="button" class="btn" data-x>Close</button>' });
    ov.querySelector('[data-x]').onclick = close;
  }

  function openClassForm({ item, day, start } = {}) {
    if (!db.courses.length || !db.classrooms.length) return toast('Add at least one course and one classroom first.');
    const d = item || { courseId: db.courses[0].id, sectionId: +state.tt.section || null, classroomId: +state.tt.room || db.classrooms[0].id, day: day || 1, start: start ?? 8 * 60, end: Math.min((start ?? 8 * 60) + 90, END_MIN) };
    const opts = (arr, label, v) => arr.map((x) => `<option value="${x.id}" ${x.id === v ? 'selected' : ''}>${esc(label(x))}</option>`).join('');
    const { ov, close } = openModal({
      title: item ? 'Edit class' : 'Add class',
      body: `<div class="field full"><label>Course</label><select class="input" name="courseId">${opts(db.courses, (c) => `${c.name}${c.instructorId ? ' — ' + by(db.users, c.instructorId)?.displayName : ''}`, d.courseId)}</select></div>
        <div class="field"><label>Section</label><select class="input" name="sectionId"><option value="">— None —</option>${opts(db.sections, (s) => s.name, d.sectionId)}</select></div>
        <div class="field"><label>Room</label><select class="input" name="classroomId">${opts(db.classrooms, (r) => `${r.name} (${r.capacity})`, d.classroomId)}</select></div>
        <div class="field full"><label>Day</label><select class="input" name="day">${[1, 2, 3, 4, 5, 6].map((n) => `<option value="${n}" ${n === d.day ? 'selected' : ''}>${DAYS[n]}</option>`).join('')}</select></div>
        <div class="field"><label>Start</label><input class="input" type="time" name="start" step="900" value="${toHHMM(d.start)}"/></div>
        <div class="field"><label>End</label><input class="input" type="time" name="end" step="900" value="${toHHMM(d.end)}"/></div>
        <div class="error-box" hidden></div>`,
      foot: `${item ? '<button type="button" class="btn danger left" data-del>Delete</button>' : ''}<button type="button" class="btn" data-x>Cancel</button><button type="submit" class="btn primary">${item ? 'Save changes' : 'Add class'}</button>`,
    });
    ov.querySelector('[data-x]').onclick = close;
    ov.querySelector('[data-del]')?.addEventListener('click', async () => { close(); if (await confirmBox('Delete class?', 'This removes the class from the timetable.')) { db.schedules = db.schedules.filter((s) => s.id !== item.id); save(); toast('Class deleted'); render(); } });
    const err = ov.querySelector('.error-box');
    ov.querySelector('form').onsubmit = (e) => {
      e.preventDefault();
      const fd = new FormData(e.target);
      const v = { courseId: +fd.get('courseId'), sectionId: +fd.get('sectionId') || null, classroomId: +fd.get('classroomId'), day: +fd.get('day'), start: fromHHMM(fd.get('start') || '00:00'), end: fromHHMM(fd.get('end') || '00:00'), excludeId: item?.id };
      const msg = validate(v);
      if (msg) { err.hidden = false; err.textContent = msg; return; }
      const { excludeId, ...rec } = v;
      if (item) Object.assign(item, rec); else db.schedules.push({ id: nextId(db.schedules), ...rec });
      save(); close(); toast(item ? 'Class updated' : 'Class added'); render();
    };
  }

  /* ======================= Shell / routing ======================= */
  function loginView() {
    return `<div class="login">
      <aside class="login-art">
        <div class="brand"><div class="brand-mark">${icon('calendar')}</div><div><b>Jikan</b><span>School Scheduler</span></div></div>
        <div><h2>Timetables without the headaches.</h2><p>Manage students, sections, courses and classrooms, and build a weekly schedule that catches conflicts before they happen.</p>
        <div class="pills"><span>Conflict detection</span><span>Role-based access</span><span>CSV import / export</span></div></div>
        <small style="opacity:.7">Capstone project · STI College Davao</small>
      </aside>
      <main class="login-form"><form class="login-box" id="login" novalidate>
        <div><h1>Sign in</h1></div><p>Use the demo account or sign in as an instructor.</p>
        <div class="field"><label for="u">Username</label><input class="input" id="u" autocomplete="username" value="admin" /></div>
        <div class="field"><label for="p">Password</label><input class="input" id="p" type="password" autocomplete="current-password" value="admin" /></div>
        <div class="error-box" id="lerr" hidden></div>
        <button class="btn primary" type="submit" style="padding:12px">Sign in</button>
        <div class="divider">or</div>
        <button class="btn" type="button" id="guest">Explore as read-only guest</button>
        <div class="hint">Demo data is stored only in your browser. Admin: <b>admin / admin</b>. Instructors use their username for both fields (e.g. <b>solomon</b>).</div>
      </form></main></div>`;
  }

  function bindLogin() {
    $('#login').onsubmit = async (e) => {
      e.preventDefault();
      const u = db.users.find((x) => x.username.toLowerCase() === $('#u').value.trim().toLowerCase());
      const ok = u && u.active && u.pw === (await sha($('#p').value));
      if (!ok) { const er = $('#lerr'); er.hidden = false; er.textContent = u && !u.active ? 'This account is disabled.' : 'Incorrect username or password.'; return; }
      setSession({ userId: u.id }); location.hash = '#/dashboard'; render();
    };
    $('#guest').onclick = () => {
      let g = db.users.find((x) => x.username === 'guest');
      if (!g) {
        let role = db.roles.find((r) => r.name === 'Guest');
        if (!role) { role = { id: nextId(db.roles), name: 'Guest', description: 'Read-only demo access', modules: ['dashboard', 'scheduling', 'students', 'sections', 'courses', 'classrooms'], canEdit: false }; db.roles.push(role); }
        g = { id: nextId(db.users), username: 'guest', displayName: 'Guest Viewer', roleId: role.id, active: true, pw: 'x' }; db.users.push(g); save();
      }
      setSession({ userId: g.id }); location.hash = '#/dashboard'; render();
    };
  }

  const routeKey = () => (location.hash.replace(/^#\/?/, '') || 'dashboard').split('?')[0];

  function shell(inner) {
    const u = me(), allowed = MODULES.filter((m) => canView(m.key));
    const cur = routeKey();
    const dark = document.documentElement.dataset.theme === 'dark';
    return `<div class="shell">
      <aside class="sidebar" id="sb">
        <div class="brand"><div class="brand-mark">${icon('calendar')}</div><div><b>Jikan</b><span>School Scheduler</span></div></div>
        <nav class="nav" aria-label="Main">
          ${allowed.map((m, i) => `${m.key === 'users' ? '<div class="nav-label">Administration</div>' : i === 0 ? '<div class="nav-label">Workspace</div>' : ''}<a href="#/${m.key}" class="${cur === m.key ? 'active' : ''}">${icon(m.icon)}<span>${m.label}</span></a>`).join('')}
        </nav>
        <div class="sidebar-foot">
          <div class="me"><span class="avatar" style="background:${colorFor(u.displayName)}">${esc(initials(u.displayName))}</span><div><b>${esc(u.displayName)}</b><span>${esc(myRole()?.name || '')}</span></div></div>
          <div class="foot-actions"><button class="btn sm" id="theme" style="flex:1">${icon(dark ? 'sun' : 'moon')} ${dark ? 'Light' : 'Dark'}</button><button class="btn sm" id="logout" style="flex:1">${icon('logout')} Sign out</button></div>
          ${canEdit() ? `<button class="btn ghost sm" id="reset">${icon('refresh')} Reset demo data</button>` : ''}
        </div>
      </aside>
      <div><div style="padding:14px 18px 0"><button class="btn icon menu-btn" id="menu" aria-label="Open menu">${icon('menu')}</button></div><main class="main" id="view">${inner}</main></div>
    </div>`;
  }

  function render() {
    const app = $('#app');
    if (!db) return;
    if (!session || !me()) { app.innerHTML = loginView(); bindLogin(); return; }
    let key = routeKey();
    if (!MODULES.some((m) => m.key === key) || !canView(key)) { key = MODULES.find((m) => canView(m.key))?.key || 'dashboard'; history.replaceState(null, '', '#/' + key); }
    const scroll = window.scrollY;
    const inner = key === 'dashboard' ? viewDashboard() : key === 'scheduling' ? viewScheduling() : viewEntity(key);
    app.innerHTML = shell(inner);
    if (key === 'scheduling') bindScheduling(); else if (key !== 'dashboard') bindEntity(key);
    $('#logout').onclick = () => { setSession(null); location.hash = ''; render(); };
    $('#theme').onclick = () => { const d = document.documentElement.dataset.theme === 'dark'; if (d) delete document.documentElement.dataset.theme; else document.documentElement.dataset.theme = 'dark'; try { localStorage.setItem('jikan.theme', d ? 'light' : 'dark'); } catch {} render(); };
    $('#menu').onclick = () => $('#sb').classList.toggle('open');
    document.querySelectorAll('.nav a').forEach((a) => a.addEventListener('click', () => $('#sb').classList.remove('open')));
    $('#reset')?.addEventListener('click', async () => { if (await confirmBox('Reset demo data?', 'All changes you made in this browser will be replaced with the original sample data.', 'Reset')) { db = await buildSeed(); save(); toast('Demo data restored'); render(); } });
    window.scrollTo(0, scroll);
  }

  window.addEventListener('hashchange', () => { document.querySelectorAll('.overlay').forEach((o) => o.remove()); render(); });
  loadDb().then(render);
})();
