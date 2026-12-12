import {
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  BadgeCheck,
  CalendarDays,
  Check,
  CheckCircle2,
  Clock3,
  Droplets,
  Heart,
  Home,
  House,
  ShieldCheck,
  Sparkles,
  Star,
  Wrench,
  Zap,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import Footer from '../components/Footer.jsx'
import Navbar from '../components/Navbar.jsx'
import ServiceCard from '../components/ServiceCard.jsx'

const services = [
  {
    icon: Droplets,
    title: 'Plumbing',
    label: 'Fix the flow',
    description: 'From leaky taps to bigger repairs, get water worries sorted by a trusted pro.',
    tint: 'bg-sky-50 text-sky-700',
  },
  {
    icon: Zap,
    title: 'Electrical',
    label: 'Power, safely',
    description: 'Safe, reliable help with lighting, outlets, wiring and everyday fixes.',
    tint: 'bg-amber-50 text-amber-700',
  },
  {
    icon: Sparkles,
    title: 'Cleaning',
    label: 'A fresh start',
    description: 'Come home to a space that feels cared for, from quick cleans to deep refreshes.',
    tint: 'bg-violet-50 text-violet-700',
  },
  {
    icon: Wrench,
    title: 'Appliance repair',
    label: 'Back to working',
    description: 'Thoughtful repairs that get the hardworking things in your home running again.',
    tint: 'bg-orange-50 text-orange-700',
  },
]

const steps = [
  {
    number: '01',
    icon: CalendarDays,
    title: 'Tell us what you need',
    description: 'Choose a service and a time that works for your day.',
  },
  {
    number: '02',
    icon: BadgeCheck,
    title: 'Meet your local pro',
    description: 'We match you with a skilled, vetted professional nearby.',
  },
  {
    number: '03',
    icon: CheckCircle2,
    title: 'Enjoy a cared-for home',
    description: 'Track your visit and get back to the things you love.',
  },
]

function HeroPreview() {
  return (
    <div className="relative mx-auto w-full max-w-[540px]">
      <div className="absolute -left-7 top-16 size-28 rounded-full bg-[#f5c2a8]/70 blur-2xl sm:-left-12" />
      <div className="absolute -right-7 bottom-10 size-36 rounded-full bg-[#c4ddcb]/80 blur-2xl sm:-right-12" />

      <div className="relative rounded-[30px] border border-white/80 bg-white/75 p-3 shadow-[0_30px_90px_-40px_rgba(20,37,30,0.42)] backdrop-blur sm:rotate-[1.5deg] sm:p-4">
        <div className="overflow-hidden rounded-[23px] bg-sand-50">
          <div className="flex items-center justify-between border-b border-forest-950/[0.06] bg-white px-5 py-4 sm:px-6">
            <div className="flex items-center gap-2">
              <span className="grid size-7 place-items-center rounded-lg bg-forest-900 text-white">
                <House size={15} />
              </span>
              <span className="text-xs font-bold tracking-tight text-forest-950">my home</span>
            </div>
            <div className="flex items-center gap-2">
              <span className="size-2 rounded-full bg-emerald-500" />
              <span className="text-[10px] font-medium text-forest-950/50">All is well</span>
              <span className="ml-1 grid size-8 place-items-center rounded-full bg-[#f1e4d7] text-[10px] font-bold text-forest-900">
                AM
              </span>
            </div>
          </div>

          <div className="p-5 sm:p-6">
            <div className="mb-5 flex items-end justify-between">
              <div>
                <p className="mb-1 text-[10px] font-medium uppercase tracking-[0.15em] text-forest-950/40">
                  Tuesday, October 14
                </p>
                <h2 className="text-xl font-semibold tracking-tight text-forest-950 sm:text-2xl">
                  Good morning, Alex
                </h2>
                <p className="mt-1 text-xs text-forest-950/50">Your home is in good hands.</p>
              </div>
              <span className="hidden size-10 place-items-center rounded-2xl bg-[#e9efe9] text-forest-800 sm:grid">
                <Home size={18} />
              </span>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div className="rounded-[18px] bg-forest-900 p-4 text-white">
                <div className="flex items-center justify-between">
                  <span className="text-[10px] font-medium text-white/60">Home care score</span>
                  <Sparkles size={14} className="text-[#f3b99f]" />
                </div>
                <div className="mt-4 flex items-end gap-1.5">
                  <span className="text-4xl font-semibold leading-none">92</span>
                  <span className="mb-0.5 text-[10px] text-white/50">/ 100</span>
                </div>
                <div className="mt-4 h-1.5 overflow-hidden rounded-full bg-white/15">
                  <div className="h-full w-[92%] rounded-full bg-[#efb092]" />
                </div>
              </div>

              <div className="rounded-[18px] bg-[#f0e9dd] p-4">
                <div className="flex items-center justify-between">
                  <span className="text-[10px] font-medium text-forest-950/50">Saved this year</span>
                  <Clock3 size={14} className="text-forest-800/60" />
                </div>
                <div className="mt-4 flex items-end gap-1">
                  <span className="text-3xl font-semibold leading-none tracking-tight text-forest-950">
                    12
                  </span>
                  <span className="mb-0.5 text-[10px] text-forest-950/50">hours</span>
                </div>
                <p className="mt-3 text-[10px] text-forest-950/50">More time for what matters</p>
              </div>
            </div>

            <div className="mt-3 rounded-[18px] border border-forest-950/[0.07] bg-white p-4">
              <div className="mb-3 flex items-center justify-between">
                <span className="text-xs font-semibold text-forest-950">Coming up</span>
                <a href="#how-it-works" className="text-[10px] font-semibold text-coral-600">
                  View schedule
                </a>
              </div>
              <div className="flex items-center gap-3">
                <span className="grid size-10 shrink-0 place-items-center rounded-[14px] bg-sky-50 text-sky-700">
                  <Droplets size={18} />
                </span>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-xs font-semibold text-forest-950">Kitchen faucet repair</p>
                  <p className="mt-1 text-[10px] text-forest-950/50">Today, 2:30 PM · Marco R.</p>
                </div>
                <span className="rounded-full bg-emerald-50 px-2.5 py-1 text-[9px] font-bold text-emerald-700">
                  Confirmed
                </span>
              </div>
            </div>

            <div className="mt-3 flex items-center justify-between px-1">
              <div className="flex items-center gap-1.5">
                <ShieldCheck size={14} className="text-forest-800/60" />
                <span className="text-[10px] text-forest-950/50">Your home, handled with care</span>
              </div>
              <div className="flex items-center gap-1 text-[10px] font-semibold text-forest-950">
                <Star size={12} fill="currentColor" className="text-amber-500" />
                4.9
              </div>
            </div>
          </div>
        </div>
      </div>

      <div className="absolute -left-3 top-1/2 hidden -translate-y-1/2 items-center gap-3 rounded-2xl border border-white/80 bg-white p-3.5 shadow-[0_15px_40px_-20px_rgba(20,37,30,0.45)] sm:flex">
        <span className="grid size-9 place-items-center rounded-xl bg-emerald-50 text-emerald-700">
          <Check size={17} />
        </span>
        <div>
          <p className="text-[11px] font-bold text-forest-950">Pro vetted</p>
          <p className="mt-0.5 text-[9px] text-forest-950/45">People you can trust</p>
        </div>
      </div>
      <div className="absolute -right-2 bottom-10 hidden items-center gap-2 rounded-2xl border border-white/80 bg-white px-4 py-3 shadow-[0_15px_40px_-20px_rgba(20,37,30,0.45)] sm:flex">
        <span className="grid size-8 place-items-center rounded-xl bg-[#fff3e8] text-coral-600">
          <Star size={15} fill="currentColor" />
        </span>
        <div>
          <p className="text-[11px] font-bold text-forest-950">Loved by neighbors</p>
          <p className="text-[9px] text-forest-950/45">4.9 average rating</p>
        </div>
      </div>
    </div>
  )
}

function HomePage() {
  return (
    <div className="overflow-hidden">
      <Navbar />

      <main>
        <section id="home" className="relative">
          <div className="absolute inset-x-0 top-0 -z-10 h-[680px] bg-[radial-gradient(ellipse_at_68%_36%,rgba(225,235,223,0.8),transparent_42%),linear-gradient(180deg,#f7f8f4_0%,#f7f8f4_80%,#fff_100%)]" />
          <div className="mx-auto grid grid-cols-1 max-w-7xl items-center gap-14 px-5 pb-20 pt-14 sm:px-8 sm:pt-20 lg:grid-cols-[0.95fr_1.05fr] lg:gap-16 lg:px-10 lg:pb-28 lg:pt-[88px]">
            <div className="relative z-10 min-w-0">
              <div className="mb-7 inline-flex max-w-full flex-wrap items-center gap-2 rounded-full border border-forest-950/[0.08] bg-white/75 px-3.5 py-2">
                <Sparkles size={14} className="text-coral-600" />
                <span className="text-[10px] font-bold uppercase tracking-[0.16em] text-forest-800">
                  Home care, made simple
                </span>
              </div>

              <h1 className="max-w-[620px] text-[clamp(2.25rem,12vw,5.6rem)] font-semibold leading-[0.98] tracking-[-0.065em] text-forest-950">
                Home feels
                <br />
                better when
                <br />
                <span className="font-serif font-medium italic tracking-[-0.07em] text-coral-600">
                  it’s cared for.
                </span>
              </h1>

              <p className="mt-7 max-w-[470px] text-base leading-7 text-forest-950/65 sm:text-lg sm:leading-8">
                From the little fixes to the big to-dos, HomeAssist brings trusted local pros and
                thoughtful home care together in one easy place.
              </p>

              <div className="mt-8 flex flex-col gap-3 min-[420px]:flex-row">
                <a
                  href="#services"
                  className="inline-flex min-h-12 items-center justify-center gap-2 rounded-full bg-coral-500 px-6 text-sm font-semibold text-white shadow-[0_10px_25px_-12px_rgba(216,100,72,0.8)] transition hover:-translate-y-0.5 hover:bg-coral-600"
                >
                  Find a service <ArrowRight size={17} />
                </a>
                <a
                  href="#how-it-works"
                  className="inline-flex min-h-12 items-center justify-center gap-2 rounded-full border border-forest-950/15 bg-white/60 px-6 text-sm font-semibold text-forest-950 transition hover:border-forest-950/30 hover:bg-white"
                >
                  See how it works <ArrowDown size={15} />
                </a>
              </div>

              <div className="mt-10 flex flex-wrap items-center gap-x-6 gap-y-3">
                <div className="flex -space-x-2">
                  {[
                    'bg-[#d6b49b]',
                    'bg-[#9bb7a4]',
                    'bg-[#d59b83]',
                    'bg-[#c3b9a2]',
                  ].map((color, index) => (
                    <span
                      key={color}
                      className={`grid size-8 place-items-center rounded-full border-2 border-sand-50 ${color} text-[9px] font-bold text-forest-950`}
                    >
                      {['JM', 'AL', 'SR', 'KT'][index]}
                    </span>
                  ))}
                </div>
                <div>
                  <div className="flex items-center gap-1 text-amber-500">
                    {Array.from({ length: 5 }, (_, index) => (
                      <Star key={index} size={12} fill="currentColor" />
                    ))}
                    <span className="ml-1 text-[11px] font-bold text-forest-950">4.9/5</span>
                  </div>
                  <p className="mt-1 text-[10px] text-forest-950/50">Loved by homeowners nearby</p>
                </div>
              </div>
            </div>

            <HeroPreview />
          </div>

          <div className="mx-auto max-w-7xl px-5 pb-12 sm:px-8 lg:px-10">
            <div className="flex flex-col items-start justify-between gap-4 border-t border-forest-950/10 pt-6 sm:flex-row sm:items-center">
              <p className="text-[10px] font-bold uppercase tracking-[0.19em] text-forest-950/40">
                The little details that make a difference
              </p>
              <div className="flex flex-wrap gap-x-6 gap-y-2 text-[11px] font-medium text-forest-950/60">
                <span className="inline-flex items-center gap-1.5"><ShieldCheck size={14} /> Vetted professionals</span>
                <span className="inline-flex items-center gap-1.5"><Clock3 size={14} /> Flexible scheduling</span>
                <span className="inline-flex items-center gap-1.5"><Heart size={14} /> Neighbor-approved care</span>
              </div>
            </div>
          </div>
        </section>

        <section id="services" className="bg-white py-20 sm:py-24 lg:py-28">
          <div className="mx-auto max-w-7xl px-5 sm:px-8 lg:px-10">
            <div className="mb-10 flex flex-col justify-between gap-5 sm:mb-12 sm:flex-row sm:items-end">
              <div>
                <p className="mb-3 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
                  Care for every corner
                </p>
                <h2 className="max-w-xl text-3xl font-semibold leading-tight tracking-[-0.045em] text-forest-950 sm:text-4xl">
                  Good help for the things that make a house a home.
                </h2>
              </div>
              <a
                href="#how-it-works"
                className="inline-flex w-fit items-center gap-2 text-sm font-semibold text-forest-900 transition hover:text-coral-600"
              >
                Explore all services <ArrowUpRight size={16} />
              </a>
            </div>

            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
              {services.map((service) => (
                <ServiceCard key={service.title} {...service} />
              ))}
            </div>

            <div className="mt-7 flex flex-col items-start justify-between gap-4 rounded-[22px] bg-sand-50 px-6 py-5 sm:flex-row sm:items-center sm:px-8">
              <p className="text-sm text-forest-950/65">
                Not sure what you need? <span className="font-semibold text-forest-950">We’ll help you figure it out.</span>
              </p>
              <a
                href="#contact"
                className="inline-flex items-center gap-2 text-sm font-semibold text-coral-600"
              >
                Talk to our team <ArrowRight size={15} />
              </a>
            </div>
          </div>
        </section>

        <section id="about" className="bg-sand-50 py-20 sm:py-24 lg:py-28">
          <div className="mx-auto grid max-w-7xl gap-12 px-5 sm:px-8 lg:grid-cols-[0.85fr_1.15fr] lg:items-center lg:gap-20 lg:px-10">
            <div className="relative min-h-[310px] overflow-hidden rounded-[30px] bg-[#e6ede5] p-7 sm:min-h-[380px] sm:p-10">
              <div className="absolute -right-16 -top-20 size-64 rounded-full border-[1px] border-forest-900/10" />
              <div className="absolute -right-4 -top-8 size-40 rounded-full border-[1px] border-forest-900/10" />
              <div className="absolute bottom-[-80px] left-[-55px] size-60 rounded-full bg-[#f1cbb5]/75 blur-2xl" />
              <div className="relative flex h-full min-h-[260px] flex-col justify-between sm:min-h-[300px]">
                <div className="max-w-[280px]">
                  <span className="grid size-12 place-items-center rounded-2xl bg-white/80 text-forest-800">
                    <House size={22} />
                  </span>
                  <p className="mt-7 font-serif text-3xl italic leading-tight text-forest-950 sm:text-[2.4rem]">
                    A little care goes a long way.
                  </p>
                </div>
                <div className="flex items-end justify-between">
                  <div>
                    <p className="text-5xl font-semibold tracking-[-0.07em] text-forest-950">2.4k+</p>
                    <p className="mt-1 text-xs text-forest-950/55">homes feeling more cared for</p>
                  </div>
                  <div className="mb-1 grid size-14 place-items-center rounded-full bg-coral-500 text-white">
                    <Heart className="size-6" />
                  </div>
                </div>
              </div>
            </div>

            <div>
              <p className="mb-3 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
                Home is personal
              </p>
              <h2 className="max-w-2xl text-3xl font-semibold leading-[1.13] tracking-[-0.05em] text-forest-950 sm:text-[2.7rem]">
                More than a service. A little peace of mind.
              </h2>
              <p className="mt-5 max-w-xl text-sm leading-7 text-forest-950/60 sm:text-base">
                Finding someone you trust to care for your home shouldn’t be another chore. We bring
                dependable local professionals, clear communication and thoughtful details into one
                calm, simple experience.
              </p>
              <div className="mt-7 space-y-3.5">
                {[
                  'Professionals reviewed for skill and care',
                  'Simple scheduling that fits your routine',
                  'One place to keep every home task in view',
                ].map((item) => (
                  <p key={item} className="flex items-center gap-3 text-sm font-medium text-forest-900">
                    <span className="grid size-6 shrink-0 place-items-center rounded-full bg-forest-100 text-forest-800">
                      <Check size={13} strokeWidth={2.5} />
                    </span>
                    {item}
                  </p>
                ))}
              </div>
              <Link
                to="/register"
                className="mt-8 inline-flex items-center gap-2 text-sm font-semibold text-forest-900 transition hover:text-coral-600"
              >
                Get to know us <ArrowRight size={16} />
              </Link>
            </div>
          </div>
        </section>

        <section id="how-it-works" className="relative overflow-hidden bg-forest-950 py-20 text-white sm:py-24 lg:py-28">
          <div className="absolute -right-40 -top-48 size-[500px] rounded-full border border-white/[0.07]" />
          <div className="absolute -right-20 -top-28 size-[340px] rounded-full border border-white/[0.07]" />
          <div className="relative mx-auto max-w-7xl px-5 sm:px-8 lg:px-10">
            <div className="max-w-xl">
              <p className="mb-3 text-[10px] font-bold uppercase tracking-[0.2em] text-[#f6b6a4]">
                Simple from the start
              </p>
              <h2 className="text-3xl font-semibold leading-tight tracking-[-0.045em] sm:text-4xl">
                Home care, without the homework.
              </h2>
              <p className="mt-4 max-w-lg text-sm leading-7 text-white/55">
                A few simple steps from “I should fix that” to “glad that’s taken care of.”
              </p>
            </div>

            <div className="mt-12 grid gap-8 md:grid-cols-3 md:gap-6 lg:mt-16">
              {steps.map(({ number, icon: Icon, title, description }) => (
                <article key={number} className="relative border-t border-white/15 pt-5">
                  <div className="mb-9 flex items-center justify-between">
                    <span className="grid size-12 place-items-center rounded-2xl bg-white/[0.08] text-[#f6b6a4]">
                      <Icon size={21} strokeWidth={1.7} />
                    </span>
                    <span className="font-serif text-3xl italic text-white/25">{number}</span>
                  </div>
                  <h3 className="text-lg font-semibold tracking-tight">{title}</h3>
                  <p className="mt-2 max-w-xs text-sm leading-6 text-white/55">{description}</p>
                </article>
              ))}
            </div>
            <a
              href="#services"
              className="mt-10 inline-flex items-center gap-2 rounded-full bg-white px-5 py-3 text-sm font-semibold text-forest-950 transition hover:bg-[#f6b6a4]"
            >
              Find your service <ArrowRight size={16} />
            </a>
          </div>
        </section>

        <section className="bg-white px-5 py-16 sm:px-8 sm:py-20 lg:px-10">
          <div className="mx-auto flex max-w-7xl flex-col items-start justify-between gap-7 rounded-[28px] bg-[#f1eee5] px-6 py-8 sm:px-10 sm:py-10 lg:flex-row lg:items-center lg:px-14">
            <div className="max-w-2xl">
              <p className="mb-2 text-[10px] font-bold uppercase tracking-[0.2em] text-coral-600">
                Your home called
              </p>
              <h2 className="text-2xl font-semibold leading-tight tracking-[-0.045em] text-forest-950 sm:text-3xl">
                It would love a little HomeAssist.
              </h2>
              <p className="mt-2 text-sm text-forest-950/60">
                Start with one task. We’ll take it from there.
              </p>
            </div>
            <Link
              to="/register"
              className="inline-flex shrink-0 items-center gap-2 rounded-full bg-coral-500 px-6 py-3.5 text-sm font-semibold text-white transition hover:bg-coral-600"
            >
              Get started <ArrowUpRight size={16} />
            </Link>
          </div>
        </section>
      </main>

      <Footer />
    </div>
  )
}

export default HomePage
