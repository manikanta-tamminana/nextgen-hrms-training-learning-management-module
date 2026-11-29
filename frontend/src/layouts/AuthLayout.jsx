export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <div className="grid min-h-screen lg:grid-cols-2">
      <div className="hidden flex-col justify-between bg-gradient-to-br from-brand-900 to-brand-700 p-12 text-white lg:flex">
        <div className="flex items-center gap-3">
          <img src="/emblem.png" alt="" className="size-12 rounded-full bg-white p-0.5" />
          <span className="text-lg font-bold">NextGen HRMS</span>
        </div>
        <div>
          <p className="text-4xl font-bold leading-tight">Training &amp; Learning Management</p>
          <p className="mt-4 max-w-md text-white/75">
            Record training, upload certificates and follow every submission from in progress to approved.
          </p>
        </div>
        <p className="text-xs text-white/50">HRMS internship project</p>
      </div>
      <main className="flex items-center justify-center p-6">
        <div className="w-full max-w-md">
          <img src="/emblem.png" alt="" className="mb-4 size-12 lg:hidden" />
          <h1 className="text-2xl font-bold">{title}</h1>
          <p className="mt-1 text-sm text-muted">{subtitle}</p>
          <div className="mt-6">{children}</div>
          {footer && <p className="mt-6 text-center text-sm text-muted">{footer}</p>}
        </div>
      </main>
    </div>
  )
}
