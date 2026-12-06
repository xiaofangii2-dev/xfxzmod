const http = require('http');

// 新插件默认分配 19000 端口
const PORT = 19000;

const server = http.createServer((req, res) => {
    res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
    res.end(JSON.stringify({
        lib: "xfxz-node-lib",
        status: "running"
    }));
});

server.listen(PORT, '0.0.0.0', () => {
    console.log(`[xfxz-node-lib] 底层 HTTP 服务已启动，监听端口: ${PORT}`);
});
