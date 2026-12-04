import { useEffect, useMemo, useRef, useState } from 'react';
import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';
import {
  BarChart3,
  Bell,
  CarFront,
  CheckCircle2,
  FileText,
  Fuel,
  HelpCircle,
  LayoutDashboard,
  LogOut,
  Menu,
  Receipt,
  Search,
  Settings,
  Users,
  Wrench,
  X,
} from 'lucide-react';
import { BrowserRouter, Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { remindersApi, vehiclesApi } from './api/endpoints';
import { BackendConnectionBar } from './desktop/BackendConnectionBar';
import { notifyDesktopDueAlerts } from './desktop/tauriBridge';
import { AccountsPage } from './features/accounts/AccountsPage';
import { AuthProvider } from './features/auth/AuthContext';
import { AuthPage } from './features/auth/AuthPage';
import { useAuth } from './features/auth/authContextValue';
import { DashboardPage } from './features/dashboard/DashboardPage';
import { FleetPage } from './features/fleet/FleetPage';
import { GaragePage } from './features/garage/GaragePage';
import { VehicleProfilePage } from './features/garage/VehicleProfilePage';
import { SectionWorkspacePage } from './features/workspace/SectionWorkspacePage';

const queryClient = new QueryClient();

interface NavItem {
  label: string;
  to: string;
  icon: typeof LayoutDashboard;
  match: (pathname: string) => boolean;
}

const NAV_ITEMS: NavItem[] = [
  {
    label: 'Dashboard',
    to: '/',
    icon: LayoutDashboard,
    match: (p) => p === '/' || p === '/dashboard',
  },
  {
    label: 'Vehicles',
    to: '/vehicles',
    icon: CarFront,
    match: (p) => p.startsWith('/vehicles'),
  },
  {
    label: 'Fuel & Mileage',
    to: '/fuel',
    icon: Fuel,
    match: (p) => p.startsWith('/fuel'),
  },
  {
    label: 'Maintenance',
    to: '/maintenance',
    icon: Wrench,
    match: (p) => p.startsWith('/maintenance'),
  },
  {
    label: 'Expenses',
    to: '/expenses',
    icon: Receipt,
    match: (p) => p.startsWith('/expenses'),
  },
  {
    label: 'Documents',
    to: '/documents',
    icon: FileText,
    match: (p) => p.startsWith('/documents'),
  },
  {
    label: 'Reminders',
    to: '/reminders',
    icon: Bell,
    match: (p) => p.startsWith('/reminders'),
  },
  {
    label: 'Fleet & Users',
    to: '/fleet',
    icon: Users,
    match: (p) => p.startsWith('/fleet'),
  },
  {
    label: 'Reports & Analytics',
    to: '/reports',
    icon: BarChart3,
    match: (p) => p.startsWith('/reports'),
  },
  {
    label: 'Settings',
    to: '/settings',
    icon: Settings,
    match: (p) => p.startsWith('/settings') || p.startsWith('/accounts'),
  },
];

function getInitials(name: string): string {
  const parts = name.trim().split(/\s+/);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0] ?? ''}${parts[parts.length - 1][0] ?? ''}`.toUpperCase();
}

function AppShell() {
  const { user, activeAccountId, setActiveAccountId, isInitializing, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [mobileSearchOpen, setMobileSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [searchFocused, setSearchFocused] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const searchInputRef = useRef<HTMLInputElement | null>(null);
  const mobileSearchInputRef = useRef<HTMLInputElement | null>(null);

  const { data: vehicles = [] } = useQuery({
    queryKey: ['vehicles', activeAccountId],
    queryFn: () =>
      vehiclesApi.list(activeAccountId ? { accountId: activeAccountId } : undefined),
    enabled: Boolean(user && activeAccountId),
  });

  const { data: upcomingReminders = [] } = useQuery({
    queryKey: ['upcoming-reminders', activeAccountId],
    queryFn: () => remindersApi.listUpcomingForAccount(activeAccountId!),
    enabled: Boolean(user && activeAccountId),
  });

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        searchInputRef.current?.focus();
      } else if (e.altKey && !e.ctrlKey && !e.metaKey && /^[1-7]$/.test(e.key)) {
        const targetItem = NAV_ITEMS[Number(e.key) - 1];
        if (targetItem) {
          e.preventDefault();
          navigate(targetItem.to);
        }
      } else if (e.key === 'Escape') {
        setSearchFocused(false);
        setMobileSearchOpen(false);
        setNotificationsOpen(false);
        setHelpOpen(false);
        setProfileOpen(false);
        setMobileMenuOpen(false);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [navigate]);

  useEffect(() => {
    if (!activeAccountId || upcomingReminders.length === 0) return;
    const due = upcomingReminders.filter((r) => r.status === 'DUE');
    if (due.length === 0) return;
    void notifyDesktopDueAlerts(
      `${activeAccountId}:${due.length}:${due[0].id}`,
      `GarageOS: ${due.length} Maintenance/Compliance Alert${due.length > 1 ? 's' : ''} Due`,
      due[0].title,
    );
  }, [activeAccountId, upcomingReminders]);

  const searchResults = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return [];
    const matchedVehicles = vehicles
      .filter((v) =>
        `${v.manufacturer} ${v.model} ${v.nickname ?? ''} ${v.registrationNumber} ${v.fuelType}`
          .toLowerCase()
          .includes(q),
      )
      .slice(0, 5)
      .map((v) => ({
        id: v.id,
        label: v.nickname || `${v.manufacturer} ${v.model}`,
        sub: v.registrationNumber,
        to: `/vehicles/${v.id}`,
      }));
    const matchedSections = NAV_ITEMS.filter((item) =>
      item.label.toLowerCase().includes(q),
    )
      .slice(0, 3)
      .map((item) => ({
        id: item.to,
        label: item.label,
        sub: 'Section',
        to: item.to,
      }));
    return [...matchedVehicles, ...matchedSections];
  }, [searchQuery, vehicles]);

  if (isInitializing) {
    return (
      <div className="flex min-h-[100dvh] flex-col items-center justify-center gap-4 bg-[#09070F] px-4 text-center text-sm text-[#A6A0B5]">
        <img
          src="/garageos-logo.png"
          alt="GarageOS"
          className="h-14 w-auto object-contain vc-logo-glow"
        />
        <span>Initialising GarageOS Neon Workspace...</span>
      </div>
    );
  }

  if (!user) {
    return <AuthPage />;
  }

  const dueCount = upcomingReminders.filter((r) => r.status === 'DUE').length;
  const initials = getInitials(user.fullName || 'GO');

  return (
    <div
      className="flex min-h-[100dvh] flex-col bg-[#09070F] text-[#F8F7FC]"
      style={{
        backgroundImage:
          'radial-gradient(ellipse 80% 40% at 20% 0%, rgba(118,43,255,0.18), transparent), radial-gradient(ellipse 60% 35% at 85% 0%, rgba(255,39,139,0.14), transparent)',
      }}
    >
      {/* Top Neon Dark Translucent Header */}
      <header className="sticky top-0 z-40 border-b border-[#762BFF]/30 bg-[#09070F]/90 pt-[env(safe-area-inset-top)] backdrop-blur-xl">
        <div className="flex h-16 items-center justify-between gap-2 px-3 sm:gap-3 sm:px-4 lg:px-6">
          <div className="flex min-w-0 items-center gap-2 sm:gap-3">
            <button
              type="button"
              aria-label="Open navigation menu"
              onClick={() => setMobileMenuOpen((v) => !v)}
              className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl text-[#A6A0B5] hover:bg-[#171027] hover:text-[#FF278B] lg:hidden"
            >
              {mobileMenuOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
            </button>

            <Link to="/" className="flex min-w-0 items-center gap-2.5 sm:gap-3">
              <img
                src="/garageos-logo.png"
                alt="GarageOS"
                className="h-8 w-auto shrink-0 object-contain vc-logo-glow-subtle sm:h-9"
              />
              <span className="sr-only">GarageOS</span>
              <div className="hidden leading-tight sm:block">
                <span className="block text-sm font-bold tracking-wide text-[#F8F7FC]">
                  GARAGE<span className="text-[#FF278B]">OS</span>
                </span>
                <span className="block text-[10px] tracking-wider text-[#A6A0B5] uppercase">
                  Vice City Edition
                </span>
              </div>
            </Link>
          </div>

          {/* Global Search */}
          <div className="relative mx-2 hidden max-w-md flex-1 md:block">
            <div className="relative flex items-center">
              <Search className="pointer-events-none absolute left-3 h-4 w-4 text-[#A6A0B5]" />
              <input
                ref={searchInputRef}
                type="text"
                value={searchQuery}
                onFocus={() => setSearchFocused(true)}
                onBlur={() => setTimeout(() => setSearchFocused(false), 180)}
                onChange={(e) => setSearchQuery(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && searchResults[0]) {
                    navigate(searchResults[0].to);
                    setSearchQuery('');
                    setSearchFocused(false);
                  }
                }}
                placeholder="Search vehicles, logs, documents..."
                className="w-full rounded-xl border border-[#762BFF]/35 bg-[#171027]/90 py-2 pr-16 pl-9 text-sm text-[#F8F7FC] placeholder-[#A6A0B5]/70 transition focus:border-[#FF278B] focus:ring-2 focus:ring-[#FF278B]/25 focus:outline-none"
              />
              <kbd className="pointer-events-none absolute right-2.5 rounded-md border border-[#762BFF]/40 bg-[#111426] px-1.5 py-0.5 text-[10px] font-semibold text-[#A6A0B5]">
                Ctrl + K
              </kbd>
            </div>

            {searchFocused && searchResults.length > 0 && (
              <div className="absolute top-full right-0 left-0 mt-1.5 overflow-hidden rounded-xl border border-[#FF278B]/35 bg-[#111426]/95 py-1 shadow-2xl backdrop-blur-xl">
                {searchResults.map((res) => (
                  <button
                    key={res.id}
                    type="button"
                    onMouseDown={() => {
                      navigate(res.to);
                      setSearchQuery('');
                      setSearchFocused(false);
                    }}
                    className="flex w-full items-center justify-between px-3.5 py-2 text-left text-xs hover:bg-[#762BFF]/20"
                  >
                    <span className="font-semibold text-[#F8F7FC]">{res.label}</span>
                    <span className="font-mono text-[11px] text-[#35D9E8]">{res.sub}</span>
                  </button>
                ))}
              </div>
            )}
          </div>

          {/* Right Header Utilities */}
          <div className="flex shrink-0 items-center gap-1.5 sm:gap-3">
            <button
              type="button"
              aria-label="Search"
              onClick={() => {
                setMobileSearchOpen((v) => {
                  const next = !v;
                  if (next) {
                    setTimeout(() => mobileSearchInputRef.current?.focus(), 60);
                  }
                  return next;
                });
                setNotificationsOpen(false);
                setHelpOpen(false);
                setProfileOpen(false);
              }}
              className="flex h-10 w-10 items-center justify-center rounded-full text-[#A6A0B5] transition hover:bg-[#171027] hover:text-[#FF278B] md:hidden"
            >
              <Search className="h-4 w-4" />
            </button>

            {user.accounts.length > 0 && (
              <select
                aria-label="Active Account"
                value={activeAccountId ?? ''}
                onChange={(e) => setActiveAccountId(e.target.value)}
                className="hidden max-w-44 truncate rounded-xl border border-[#762BFF]/40 bg-[#171027]/90 px-2.5 py-1.5 text-xs font-medium text-[#F8F7FC] focus:border-[#FF278B] focus:outline-none sm:block"
              >
                {user.accounts.map((acct) => (
                  <option key={acct.id} value={acct.id} className="bg-[#111426] text-[#F8F7FC]">
                    {acct.name} ({acct.accountType})
                  </option>
                ))}
              </select>
            )}

            {/* Notifications */}
            <div className="relative">
              <button
                type="button"
                aria-label="Notifications"
                onClick={() => {
                  setNotificationsOpen((v) => !v);
                  setHelpOpen(false);
                  setProfileOpen(false);
                }}
                className="relative rounded-full p-2 text-[#A6A0B5] transition hover:bg-[#171027] hover:text-[#FF278B]"
              >
                <Bell className="h-5 w-5" />
                {(dueCount > 0 || upcomingReminders.length > 0) && (
                  <span className="absolute top-1.5 right-1.5 h-2 w-2 rounded-full bg-[#FF278B] shadow-[0_0_8px_#FF278B]" />
                )}
              </button>

              {notificationsOpen && (
                <div className="fixed top-16 right-3 left-3 z-50 rounded-2xl border border-[#FF278B]/35 bg-[#111426]/95 p-3 shadow-2xl backdrop-blur-xl sm:absolute sm:top-auto sm:right-0 sm:left-auto sm:mt-2 sm:w-72">
                  <div className="mb-2 flex items-center justify-between border-b border-white/10 pb-2">
                    <span className="text-xs font-bold text-[#F8F7FC]">Maintenance Radar</span>
                    <Link
                      to="/reminders"
                      onClick={() => setNotificationsOpen(false)}
                      className="text-[11px] font-semibold text-[#FF278B] hover:underline"
                    >
                      View all
                    </Link>
                  </div>
                  {upcomingReminders.length === 0 ? (
                    <p className="py-3 text-center text-xs text-[#A6A0B5]">
                      All compliance and service schedules are up to date.
                    </p>
                  ) : (
                    <ul className="space-y-1.5">
                      {upcomingReminders.slice(0, 4).map((rem) => (
                        <li key={rem.id}>
                          <Link
                            to={`/vehicles/${rem.vehicleId}`}
                            onClick={() => setNotificationsOpen(false)}
                            className="block rounded-xl border border-white/5 bg-[#171027]/80 p-2 text-xs hover:border-[#FF278B]/40"
                          >
                            <div className="font-semibold text-[#F8F7FC]">{rem.title}</div>
                            <div className="text-[11px] text-[#A6A0B5]">
                              {rem.vehicleDisplayName} · {rem.status}
                            </div>
                          </Link>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              )}
            </div>

            {/* Help */}
            <div className="relative hidden sm:block">
              <button
                type="button"
                aria-label="Help"
                onClick={() => {
                  setHelpOpen((v) => !v);
                  setNotificationsOpen(false);
                  setProfileOpen(false);
                }}
                className="rounded-full p-2 text-[#A6A0B5] transition hover:bg-[#171027] hover:text-[#35D9E8]"
              >
                <HelpCircle className="h-5 w-5" />
              </button>

              {helpOpen && (
                <div className="fixed top-16 right-3 left-3 z-50 rounded-2xl border border-[#762BFF]/40 bg-[#111426]/95 p-4 text-xs text-[#A6A0B5] shadow-2xl backdrop-blur-xl sm:absolute sm:top-auto sm:right-0 sm:left-auto sm:mt-2 sm:w-72">
                  <div className="mb-1.5 font-bold text-[#F8F7FC]">GarageOS Vice City Controls</div>
                  <ul className="space-y-1.5">
                    <li>
                      • Press <strong className="text-[#35D9E8]">Ctrl + K</strong> anywhere to jump to
                      vehicles or modules.
                    </li>
                    <li>
                      • Open any vehicle to explore its <strong className="text-[#FF278B]">360° 3D Studio</strong>.
                    </li>
                    <li>
                      • Manage Passkeys and verified mobile numbers inside{' '}
                      <strong className="text-[#F8F7FC]">Settings</strong>.
                    </li>
                  </ul>
                </div>
              )}
            </div>

            {/* Profile */}
            <div className="relative">
              <button
                type="button"
                onClick={() => {
                  setProfileOpen((v) => !v);
                  setNotificationsOpen(false);
                  setHelpOpen(false);
                }}
                className="flex items-center gap-2 rounded-full border border-[#762BFF]/30 bg-[#171027]/70 py-1 pr-2.5 pl-1 transition hover:border-[#FF278B]/50"
              >
                <div className="flex h-7 w-7 items-center justify-center rounded-full bg-gradient-to-br from-[#FF278B] to-[#762BFF] text-xs font-bold text-white shadow-[0_0_12px_rgba(255,39,139,0.45)]">
                  {initials}
                </div>
                <span className="hidden max-w-28 truncate text-xs font-semibold text-[#F8F7FC] sm:inline">
                  {user.fullName.split(' ')[0]}
                </span>
              </button>

              {profileOpen && (
                <div className="absolute right-0 mt-2 w-56 max-w-[calc(100vw-1.5rem)] rounded-2xl border border-[#762BFF]/40 bg-[#111426]/95 p-2 text-xs text-[#A6A0B5] shadow-2xl backdrop-blur-xl">
                  <div className="border-b border-white/10 px-3 py-2">
                    <div className="font-bold text-[#F8F7FC]">{user.fullName}</div>
                    <div className="truncate text-[11px] text-[#A6A0B5]">{user.email}</div>
                  </div>
                  <Link
                    to="/settings"
                    onClick={() => setProfileOpen(false)}
                    className="mt-1 flex items-center gap-2 rounded-xl px-3 py-2 font-medium text-[#F8F7FC] hover:bg-[#762BFF]/20"
                  >
                    <Settings className="h-3.5 w-3.5 text-[#35D9E8]" />
                    Settings &amp; Passkeys
                  </Link>
                  <button
                    type="button"
                    onClick={() => {
                      setProfileOpen(false);
                      void logout();
                    }}
                    className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left font-medium text-[#FF4D68] hover:bg-[#FF4D68]/10"
                  >
                    <LogOut className="h-3.5 w-3.5" />
                    Sign out
                  </button>
                </div>
              )}
            </div>
          </div>
        </div>
        {mobileSearchOpen && (
          <div className="border-t border-[#762BFF]/20 px-4 pt-2 pb-3 md:hidden">
            <div className="relative">
              <Search className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#A6A0B5]" />
              <input
                ref={mobileSearchInputRef}
                type="search"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search vehicles, plates, or sections..."
                className="w-full rounded-full border border-[#762BFF]/35 bg-[#171027]/90 py-2.5 pr-9 pl-10 text-base text-[#F8F7FC] placeholder-[#A6A0B5] outline-none focus:border-[#35D9E8]"
              />
              {searchQuery && (
                <button
                  type="button"
                  onClick={() => setSearchQuery('')}
                  aria-label="Clear search"
                  className="absolute top-1/2 right-3 -translate-y-1/2 text-xs text-[#A6A0B5] hover:text-[#F8F7FC]"
                >
                  Clear
                </button>
              )}
              {searchResults.length > 0 && (
                <div className="absolute top-full right-0 left-0 z-50 mt-2 max-h-64 overflow-y-auto rounded-2xl border border-[#762BFF]/40 bg-[#111426]/95 p-2 shadow-2xl backdrop-blur-xl">
                  {searchResults.map((res) => (
                    <button
                      key={res.id}
                      type="button"
                      onClick={() => {
                        navigate(res.to);
                        setSearchQuery('');
                        setMobileSearchOpen(false);
                      }}
                      className="flex min-h-[44px] w-full items-center justify-between rounded-xl px-3 py-2 text-left text-sm transition hover:bg-[#762BFF]/20"
                    >
                      <span className="font-medium text-[#F8F7FC]">{res.label}</span>
                      <span className="text-xs text-[#35D9E8]">{res.sub}</span>
                    </button>
                  ))}
                </div>
              )}
            </div>
          </div>
        )}
      </header>

      <div className="flex flex-1">
        {/* Desktop Dark Translucent Sidebar */}
        <aside className="hidden w-64 shrink-0 flex-col justify-between border-r border-[#762BFF]/25 bg-[#111426]/75 p-3.5 backdrop-blur-xl lg:flex">
          <nav className="space-y-1">
            {NAV_ITEMS.map((item) => {
              const Icon = item.icon;
              const active = item.match(location.pathname);
              return (
                <Link
                  key={item.to}
                  to={item.to}
                  className={`group flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
                    active
                      ? 'border border-[#FF278B]/45 bg-gradient-to-r from-[#FF278B]/20 to-[#762BFF]/20 font-semibold text-[#F8F7FC] shadow-[0_0_18px_rgba(255,39,139,0.16)]'
                      : 'border border-transparent text-[#A6A0B5] hover:border-[#762BFF]/25 hover:bg-[#171027]/70 hover:text-[#F8F7FC]'
                  }`}
                >
                  <Icon
                    className={`h-4 w-4 transition ${
                      active
                        ? 'text-[#FF278B] drop-shadow-[0_0_6px_rgba(255,39,139,0.75)]'
                        : 'text-[#A6A0B5] group-hover:text-[#35D9E8]'
                    }`}
                  />
                  <span>{item.label}</span>
                </Link>
              );
            })}
          </nav>

          <div className="rounded-2xl border border-[#762BFF]/30 bg-[#171027]/75 p-3.5 text-xs">
            <div className="flex items-center justify-between">
              <span className="font-bold text-[#F8F7FC]">GarageOS Telemetry</span>
              <span className="h-2 w-2 rounded-full bg-[#42D99A] shadow-[0_0_8px_#42D99A]" />
            </div>
            <div className="mt-1.5 flex items-center gap-1.5 text-[#42D99A]">
              <CheckCircle2 className="h-3.5 w-3.5" />
              <span className="font-medium">All systems online</span>
            </div>
            <div className="mt-1 text-[11px] text-[#A6A0B5]">
              {vehicles.length} vehicle{vehicles.length === 1 ? '' : 's'} connected
            </div>
          </div>
        </aside>

        {/* Mobile / Tablet Slide-over Drawer */}
        {mobileMenuOpen && (
          <div className="fixed inset-0 z-50 flex lg:hidden">
            <div
              className="fixed inset-0 bg-[#09070F]/80 backdrop-blur-sm"
              onClick={() => setMobileMenuOpen(false)}
            />
            <div className="relative z-10 flex w-72 max-w-[85vw] flex-col justify-between overflow-y-auto overscroll-contain border-r border-[#FF278B]/30 bg-[#111426] p-4 pt-[max(1rem,env(safe-area-inset-top))] pb-[max(1rem,env(safe-area-inset-bottom))] shadow-2xl">
              <div>
                <div className="mb-4 flex items-center justify-between border-b border-white/10 pb-3">
                  <img
                    src="/garageos-logo.png"
                    alt="GarageOS"
                    className="h-8 w-auto object-contain vc-logo-glow-subtle"
                  />
                  <button
                    type="button"
                    onClick={() => setMobileMenuOpen(false)}
                    className="rounded-lg p-1.5 text-[#A6A0B5] hover:bg-[#171027] hover:text-white"
                  >
                    <X className="h-5 w-5" />
                  </button>
                </div>

                {user.accounts.length > 0 && (
                  <div className="mb-3">
                    <label className="mb-1 block text-[11px] font-semibold text-[#A6A0B5]">
                      Active Account
                    </label>
                    <select
                      value={activeAccountId ?? ''}
                      onChange={(e) => setActiveAccountId(e.target.value)}
                      className="w-full rounded-xl border border-[#762BFF]/40 bg-[#171027] px-3 py-2 text-xs text-[#F8F7FC]"
                    >
                      {user.accounts.map((acct) => (
                        <option key={acct.id} value={acct.id}>
                          {acct.name} ({acct.accountType})
                        </option>
                      ))}
                    </select>
                  </div>
                )}

                <nav className="space-y-1">
                  {NAV_ITEMS.map((item) => {
                    const Icon = item.icon;
                    const active = item.match(location.pathname);
                    return (
                      <Link
                        key={item.to}
                        to={item.to}
                        onClick={() => setMobileMenuOpen(false)}
                        className={`flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium ${
                          active
                            ? 'border border-[#FF278B]/40 bg-[#FF278B]/15 text-[#F8F7FC]'
                            : 'text-[#A6A0B5] hover:bg-[#171027]'
                        }`}
                      >
                        <Icon className={`h-4 w-4 ${active ? 'text-[#FF278B]' : 'text-[#A6A0B5]'}`} />
                        <span>{item.label}</span>
                      </Link>
                    );
                  })}
                </nav>
              </div>
            </div>
          </div>
        )}

        {/* Main Workspace Canvas */}
        <main className="min-w-0 flex-1 px-4 py-6 pb-[calc(5.75rem+env(safe-area-inset-bottom))] sm:px-6 lg:px-8 lg:pb-10">
          <div className="mx-auto max-w-7xl vc-animate-enter">
            <div className="mb-4 empty:hidden">
              <BackendConnectionBar compact />
            </div>
            <Routes>
              <Route path="/" element={<DashboardPage />} />
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route path="/vehicles" element={<GaragePage />} />
              <Route path="/vehicles/:vehicleId" element={<VehicleProfilePage />} />
              <Route path="/fuel" element={<SectionWorkspacePage section="fuel" />} />
              <Route path="/maintenance" element={<SectionWorkspacePage section="maintenance" />} />
              <Route path="/expenses" element={<SectionWorkspacePage section="expenses" />} />
              <Route path="/documents" element={<SectionWorkspacePage section="documents" />} />
              <Route path="/reminders" element={<SectionWorkspacePage section="reminders" />} />
              <Route path="/fleet" element={<FleetPage />} />
              <Route path="/reports" element={<SectionWorkspacePage section="reports" />} />
              <Route path="/settings" element={<AccountsPage />} />
              <Route path="/accounts" element={<AccountsPage />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </div>
        </main>
      </div>

      {/* Mobile Touch Bottom Navigation Bar */}
      <nav className="fixed right-0 bottom-0 left-0 z-30 grid grid-cols-5 border-t border-[#762BFF]/35 bg-[#09070F]/95 pt-1.5 pb-[max(0.375rem,env(safe-area-inset-bottom))] backdrop-blur-xl lg:hidden">
        {[NAV_ITEMS[0], NAV_ITEMS[1], NAV_ITEMS[2], NAV_ITEMS[6]].map((item) => {
          const Icon = item.icon;
          const active = item.match(location.pathname);
          return (
            <Link
              key={item.to}
              to={item.to}
              className={`flex min-h-[44px] flex-col items-center justify-center gap-0.5 py-1 text-[10px] font-medium ${
                active ? 'text-[#FF278B]' : 'text-[#A6A0B5]'
              }`}
            >
              <Icon className="h-4 w-4" />
              <span className="truncate">{item.label.split(' ')[0]}</span>
            </Link>
          );
        })}
        <button
          type="button"
          onClick={() => setMobileMenuOpen(true)}
          className="flex min-h-[44px] flex-col items-center justify-center gap-0.5 py-1 text-[10px] font-medium text-[#A6A0B5]"
        >
          <Menu className="h-4 w-4" />
          <span>More</span>
        </button>
      </nav>
    </div>
  );
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <BrowserRouter>
          <AppShell />
        </BrowserRouter>
      </AuthProvider>
    </QueryClientProvider>
  );
}

export default App;
