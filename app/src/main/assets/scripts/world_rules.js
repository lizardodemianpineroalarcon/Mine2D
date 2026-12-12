const GameConfig = {
    gravity: 24.0,
    chunkWidth: 16,
    blocks: {
        0: "air",
        1: "grass",
        2: "dirt",
        3: "stone"
    }
};

function onWorldReady(width, height) {
    return {
        message: `Mundo cargado (${width}x${height}) con gravedad ${GameConfig.gravity}`
    };
}
