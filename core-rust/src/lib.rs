use std::sync::Mutex;

const WORLD_WIDTH: usize = 256;
const WORLD_HEIGHT: usize = 64;

struct World {
    // Índice: y * WORLD_WIDTH + x
    tiles: Vec<u8>,
}

impl World {
    fn new() -> Self {
        let mut tiles = vec![0u8; WORLD_WIDTH * WORLD_HEIGHT];
        for x in 0..WORLD_WIDTH {
            // Ondulación simple de superficie entre y = 24 y y = 32
            let wave = (((x as f32) * 0.08).sin() * 4.0) as isize;
            let surface_y = (28 + wave).clamp(8, (WORLD_HEIGHT - 4) as isize) as usize;

            for y in surface_y..WORLD_HEIGHT {
                let block = if y == surface_y {
                    1 // Pasto
                } else if y < surface_y + 4 {
                    2 // Tierra
                } else {
                    3 // Piedra
                };
                tiles[y * WORLD_WIDTH + x] = block;
            }
        }
        Self { tiles }
    }

    fn in_bounds(x: i32, y: i32) -> bool {
        x >= 0 && y >= 0 && (x as usize) < WORLD_WIDTH && (y as usize) < WORLD_HEIGHT
    }
}

static WORLD: Mutex<Option<World>> = Mutex::new(None);

#[no_mangle]
pub extern "C" fn rust_world_init() {
    let mut guard = WORLD.lock().unwrap();
    *guard = Some(World::new());
}

#[no_mangle]
pub extern "C" fn rust_world_get_block(x: i32, y: i32) -> i32 {
    if !World::in_bounds(x, y) {
        return 0;
    }
    let guard = WORLD.lock().unwrap();
    match guard.as_ref() {
        Some(w) => w.tiles[(y as usize) * WORLD_WIDTH + (x as usize)] as i32,
        None => 0,
    }
}

#[no_mangle]
pub extern "C" fn rust_world_set_block(x: i32, y: i32, block_id: i32) -> i32 {
    if !World::in_bounds(x, y) {
        return 0;
    }
    let mut guard = WORLD.lock().unwrap();
    if let Some(w) = guard.as_mut() {
        w.tiles[(y as usize) * WORLD_WIDTH + (x as usize)] = block_id.clamp(0, 255) as u8;
        return 1;
    }
    0
}

#[no_mangle]
pub extern "C" fn rust_world_width() -> i32 {
    WORLD_WIDTH as i32
}

#[no_mangle]
pub extern "C" fn rust_world_height() -> i32 {
    WORLD_HEIGHT as i32
              }
