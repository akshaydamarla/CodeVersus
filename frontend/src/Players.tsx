// Original pixel sprites. Both players face the center of the arena.
const knight = [
  '       sss         ',
  '     ssaaas        ',
  '    saaaaas  s     ',
  '   saahhhaassas    ',
  '   sahhhhhaaas     ',
  '   ssaaasssss      ',
  '    dddddddd       ',
  '   dmmmmmmmmd      ',
  '  dmllllllllmd     ',
  ' dmlwwwwwwlllmd    ',
  ' dmlwllllllllld    ',
  ' dmlmmmmmmmmmmmdd  ',
  ' dmlmdkkkkkkkkkkd  ',
  ' dmlmdkkkwwkkwwkd  ',
  ' dmlmdkkkwwkkwwkd  ',
  ' dmlmmmmmmmmmmmd   ',
  '  dmllllmlmlmld    ',
  '  ddmmmlmlmlmld    ',
  ' dsaddmmmmmmmdd    ',
  'dsaassddddddd      ',
  'dsasdmllmdllaad    ',
  'dssdmwlllmdaasmd   ',
  'dsadmmllmmdaasmd   ',
  'dsasddmmddmmddd    ',
  'dsssddkkllkkd      ',
  'dssddmlldmlldd     ',
  'dddmdmmmdmmmmmdd   ',
  '  dddddddddddddd   ',
]
type PixelColors = Record<string, string>
export function Knight({ right = false }: { right?: boolean }) {
  const colors: PixelColors = {
    d: '#141326',
    k: '#292643',
    m: '#666088',
    l: '#bab9dc',
    w: '#fffcec',
    s: right ? '#116d65' : '#6432c8',
    a: right ? '#2ac596' : '#9864ff',
    h: right ? '#b8ffe3' : '#dec0ff',
  }
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 32 32"
      shapeRendering="crispEdges"
      style={{ transform: right ? 'scaleX(-1)' : '' }}
    >
      <ellipse cx="12" cy="30" rx="12" ry="1.4" fill="#080912" />
      <g transform="translate(0 2)">
        {knight.flatMap((row, y) =>
          [...row].map(
            (c, x) =>
              c !== ' ' && (
                <rect
                  key={x + ':' + y}
                  fill={colors[c]}
                  x={x}
                  y={y}
                  width="1"
                  height="1"
                />
              ),
          ),
        )}
        <path
          fill={colors.d}
          d="M17 20h2v-3h3v-3h3v-3h3V8h4v5h-2v3h-3v3h-3v3h-4v3h-4v-4h1z"
        />
        <path
          fill={colors.h}
          d="M20 19h2v-2h2v-2h2v-2h2v-2h3V9h-2v3h-3v2h-2v2h-2v2h-2z"
        />
        <path
          fill={colors.a}
          d="M20 19h3v-2h2v-2h2v-2h2v-2h2v2h-2v2h-2v2h-2v2h-2v2h-3z"
        />
        <path fill="#ffc760" d="M16 17h2v2h2v2h2v2h-3v-2h-2v-2h-1z" />
        <path fill={colors.l} d="M15 21h3v3h-3z" />
      </g>
    </svg>
  )
}

export function Players() {
  return (
    <div className="players">
      <Knight />
      <b>VS</b>
      <Knight right />
    </div>
  )
}
