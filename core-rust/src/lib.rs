use std::sync::Mutex;

const WORLD_WIDTH: usize = 256;
const WORLD_HEIGHT: usize = 64;
const GRAVITY: f32 = 28.0;
const MOVE_SPEED: f32 = 6.5;
const JUMP_VELOCITY: f32 = -10.5;
const PLAYER_W: f32 = 0.7;
const PLAYER_H: f32 = 1.7;

struct Player {
    x: f32,
    y: f32,
    vx: f32,
    vy: f32,
    on_ground: bool,
    selected_block: u8, // 0 = mano vacía, 1 = pasto, 2 = tierra, 3 = piedra, 4 = madera
}

struct World {
    tiles: Vec<u8>,
    player: Player,
}

impl World {
    fn new() -> Self {
        let mut tiles = vec![0u8; WORLD_WIDTH * WORLD_HEIGHT];
        for x in 0..WORLD_WIDTH {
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

            // Generar un pequeño árbol de madera cada 18 bloques
            if x > 6 && x % 18 == 0 && surface_y > 5 {
                tiles[(surface_y - 1) * WORLD_WIDTH + x] = 4; // Tronco
                tiles[(surface_y - 2) * WORLD_WIDTH + x] = 4; // Tronco
                tiles[(surface_y - 3) * WORLD_WIDTH + x] = 1; // Copa (pasto/hojas)
            }
        }

        Self {
            tiles,
            player: Player {
                x: 10.0,
                y: 18.0,
                vx: 0.0,
                vy: 0.0,
                on_ground: false,
                selected_block: 4, // Empieza con tronco de madera en la mano
            },
        }
    }

    fn in_bounds(x: i32, y: i32) -> bool {
        x >= 0 && y >= 0 && (x as usize) < WORLD_WIDTH && (y as usize) < WORLD_HEIGHT
    }

    fn is_solid(&self, x: i32, y: i32) -> bool {
        if !Self::in_bounds(x, y) {
            return true; // Bordes del mundo sólidos
        }
        self.tiles[(y as usize) * WORLD_WIDTH + (x as usize)] != 0
    }

    fn check_aabb_collision(&self, px: f32, py: f32) -> bool {
        let min_x = px.floor() as i32;
        let max_x = (px + PLAYER_W - 0.001).floor() as i32;
        let min_y = py.floor() as i32;
        let max_y = (py + PLAYER_H - 0.001).floor() as i32;

        for y in min_y..=max_y {
            for x in min_x..=max_x {
                if self.is_solid(x, y) {
                    return true;
                }
            }
        }
        false
    }

    fn step(&mut self, dt: f32) {
        let dt = dt.clamp(0.0, 0.05);

        // Movimiento horizontal (X)
        let next_x = self.player.x + self.player.vx * dt;
        if !self.check_aabb_collision(next_x, self.player.y) {
            self.player.x = next_x;
        } else {
            self.player.vx = 0.0;
        }

        // Gravedad y movimiento vertical (Y)
        self.player.vy = (self.player.vy + GRAVITY * dt).min(22.0);
        let next_y = self.player.y + self.player.vy * dt;

        if !self.check_aabb_collision(self.player.x, next_y) {
            self.player.y = next_y;
            self.player.on_ground = false;
        } else {
            if self.player.vy > 0.0 {
                // Aterrizó sobre un bloque: alinear exactamente arriba del tile
                self.player.y = (next_y + PLAYER_H).floor() - PLAYER_H;
                self.player.on_ground = true;
            } else if self.player.vy < 0.0 {
                // Golpeó techo con la cabeza
                self.player.y = next_y.floor() + 1.0;
            }
            self.player.vy = 0.0;
        }
    }

    fn has_adjacent_block(&self, x: i32, y: i32) -> bool {
        self.is_solid(x - 1, y)
            || self.is_solid(x + 1, y)
            || self.is_solid(x, y - 1)
            || self.is_solid(x, y + 1)
    }

    fn overlaps_player(&self, bx: i32, by: i32) -> bool {
        let b_left = bx as f32;
        let b_right = b_left + 1.0;
        let b_top = by as f32;
        let b_bottom = b_top + 1.0;

        self.player.x < b_right
            && (self.player.x + PLAYER_W) > b_left
            && self.player.y < b_bottom
            && (self.player.y + PLAYER_H) > b_top
    }
}

static WORLD: Mutex<Option<World>> = Mutex::new(None);

#[no_mangle]
pub extern "C" fn rust_world_init() {
    let mut guard = WORLD.lock().unwrap();
    *guard = Some(World::new());
}

#[no_mangle]
pub extern "C" fn rust_world_step(dt: f32) {
    if let Some(w) = WORLD.lock().unwrap().as_mut() {
        w.step(dt);
    }
}

#[no_mangle]
pub extern "C" fn rust_player_set_move(dir_x: f32) {
    if let Some(w) = WORLD.lock().unwrap().as_mut() {
        w.player.vx = dir_x.clamp(-1.0, 1.0) * MOVE_SPEED;
    }
}

#[no_mangle]
pub extern "C" fn rust_player_jump() {
    if let Some(w) = WORLD.lock().unwrap().as_mut() {
        if w.player.on_ground {
            w.player.vy = JUMP_VELOCITY;
            w.player.on_ground = false;
        }
    }
}

#[no_mangle]
pub extern "C" fn rust_player_set_hand_block(block_id: i32) {
    if let Some(w) = WORLD.lock().unwrap().as_mut() {
        w.player.selected_block = block_id.clamp(0, 4) as u8;
    }
}

#[no_mangle]
pub extern "C" fn rust_player_get_x() -> f32 {
    WORLD.lock().unwrap().as_ref().map(|w| w.player.x).unwrap_or(0.0)
}

#[no_mangle]
pub extern "C" fn rust_player_get_y() -> f32 {
    WORLD.lock().unwrap().as_ref().map(|w| w.player.y).unwrap_or(0.0)
}

#[no_mangle]
pub extern "C" fn rust_world_get_block(x: i32, y: i32) -> i32 {
    if !World::in_bounds(x, y) {
        return 0;
    }
    WORLD
        .lock()
        .unwrap()
        .as_ref()
        .map(|w| w.tiles[(y as usize) * WORLD_WIDTH + (x as usize)] as i32)
        .unwrap_or(0)
}

#[no_mangle]
pub extern "C" fn rust_break_block(x: i32, y: i32) -> i32 {
    if !World::in_bounds(x, y) {
        return 0;
    }
    if let Some(w) = WORLD.lock().unwrap().as_mut() {
        let px = w.player.x + PLAYER_W * 0.5;
        let py = w.player.y + PLAYER_H * 0.5;
        let dist = ((px - (x as f32 + 0.5)).hypot(py - (y as f32 + 0.5)));
        if dist <= 5.5 && w.tiles[(y as usize) * WORLD_WIDTH + (x as usize)] != 0 {
            w.tiles[(y as usize) * WORLD_WIDTH + (x as usize)] = 0;
            return 1;
        }
    }
    0
}

#[no_mangle]
pub extern "C" fn rust_place_block(x: i32, y: i32) -> i32 {
    if !World::in_bounds(x, y) {
        return 0;
    }
    if let Some(w) = WORLD.lock().unwrap().as_mut() {
        let hand = w.player.selected_block;
        if hand == 0 {
            return 0; // Mano vacía
        }
        let idx = (y as usize) * WORLD_WIDTH + (x as usize);
        if w.tiles[idx] != 0 {
            return 0; // Ya hay un bloque ahí
        }
        let px = w.player.x + PLAYER_W * 0.5;
        let py = w.player.y + PLAYER_H * 0.5;
        let dist = (px - (x as f32 + 0.5)).hypot(py - (y as f32 + 0.5));

        if dist <= 5.5 && !w.overlaps_player(x, y) && w.has_adjacent_block(x, y) {
            w.tiles[idx] = hand;
            return 1;
        }
    }
    0
}
