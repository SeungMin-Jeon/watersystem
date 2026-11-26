import { texts } from './texts'

function App() {
  return (
    <main className="min-h-screen bg-slate-50 flex flex-col items-center justify-center gap-6 p-6">
      <h1 className="text-3xl font-bold text-slate-900">{texts.appTitle}</h1>
      <p className="text-lg text-slate-600">{texts.intro}</p>
      <button
        type="button"
        className="h-14 px-8 rounded-xl bg-indigo-600 text-white text-xl font-semibold active:bg-indigo-700"
      >
        {texts.submitReading}
      </button>
    </main>
  )
}

export default App
