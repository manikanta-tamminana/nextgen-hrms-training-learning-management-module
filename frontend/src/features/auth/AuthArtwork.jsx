import copper from '../../assets/auth/pebble-1.webp'
import gold from '../../assets/auth/pebble-2.webp'
import iris from '../../assets/auth/pebble-3.webp'
import graphite from '../../assets/auth/pebble-4.webp'
import sapphire from '../../assets/auth/pebble-5.webp'
import silver from '../../assets/auth/pebble-6.webp'

/* Clockwise from the top. x and y are offsets from the centre of the ring, in
   pixels, measured from the reference composition. */
const STONES = [
  { name: 'copper', src: copper, x: 13, y: -130, width: 70 },
  { name: 'gold', src: gold, x: 117, y: -54, width: 78 },
  { name: 'iridescent', src: iris, x: 106, y: 76, width: 72 },
  { name: 'graphite', src: graphite, x: -14, y: 128, width: 72 },
  { name: 'sapphire', src: sapphire, x: -117, y: 54, width: 68 },
  { name: 'silver', src: silver, x: -108, y: -76, width: 72 },
]

/** Rendered metal stones slowly circling. Purely decorative. */
export default function AuthArtwork() {
  return (
    <div aria-hidden="true" className="auth-orbit">
      {STONES.map((stone, index) => (
        <div key={stone.name} className="auth-slot" style={{ '--x': `${stone.x}px`, '--y': `${stone.y}px`, '--delay': `${-index * 1.2}s` }}>
          {/* Turns against the orbit, so every stone stays upright. */}
          <div className="auth-upright">
            <div className="auth-object">
              <img src={stone.src} alt="" width={stone.width} height={stone.width} />
            </div>
          </div>
        </div>
      ))}
    </div>
  )
}
