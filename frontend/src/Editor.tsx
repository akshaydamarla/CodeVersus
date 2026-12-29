import { useEffect, useRef } from 'react'
import { EditorView, keymap } from '@codemirror/view'
import { basicSetup } from 'codemirror'
import { java } from '@codemirror/lang-java'
import { oneDark } from '@codemirror/theme-one-dark'
import { indentWithTab } from '@codemirror/commands'

export default function Editor({
  initial,
  save,
}: {
  initial: string
  save: (code: string) => void
}) {
  const mount = useRef<HTMLDivElement>(null)
  const onChange = useRef(save)
  onChange.current = save
  const doc = useRef(initial)
  useEffect(() => {
    const editor = new EditorView({
      parent: mount.current!,
      doc: doc.current,
      extensions: [
        basicSetup,
        java(),
        oneDark,
        keymap.of([indentWithTab]),
        EditorView.contentAttributes.of({ 'aria-label': 'Java solution' }),
        EditorView.updateListener.of((update) => {
          if (update.docChanged) onChange.current(update.state.doc.toString())
        }),
      ],
    })
    return () => editor.destroy()
  }, [])
  return <div className="editor" ref={mount} />
}
