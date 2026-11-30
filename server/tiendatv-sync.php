<?php
// TiendaTV Cross-Device Sync Endpoint (Upload to your Spaceship hosting public_html/)
// Syncs Favorites + Continue Watching + Resume Timestamps by 6-character code.
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store');

$dataDir = __DIR__ . '/tiendatv_sync_store';
if (!is_dir($dataDir)) {
    @mkdir($dataDir, 0750, true);
    @file_put_contents($dataDir . '/.htaccess', "Deny from all
");
}

$action = $_GET['action'] ?? '';
$rawCode = strtoupper(preg_replace('/[^A-Z0-9]/', '', $_GET['code'] ?? ''));

if (strlen($rawCode) < 4 || strlen($rawCode) > 12) {
    http_response_code(400);
    echo json_encode(['error' => 'Invalid code']);
    exit;
}

$file = $dataDir . '/' . $rawCode . '.json';

if ($action === 'push') {
    $raw = file_get_contents('php://input');
    if (!$raw || strlen($raw) > 512000) {
        http_response_code(400);
        echo json_encode(['error' => 'Invalid payload']);
        exit;
    }
    $decoded = json_decode($raw, true);
    if (!is_array($decoded)) {
        http_response_code(400);
        echo json_encode(['error' => 'Invalid JSON']);
        exit;
    }
    file_put_contents($file, json_encode($decoded), LOCK_EX);
    echo json_encode(['ok' => true, 'code' => $rawCode]);
    exit;
}

if ($action === 'pull') {
    if (!is_file($file)) {
        http_response_code(404);
        echo json_encode(['error' => 'Code not found']);
        exit;
    }
    readfile($file);
    exit;
}

http_response_code(400);
echo json_encode(['error' => 'Unsupported action']);
