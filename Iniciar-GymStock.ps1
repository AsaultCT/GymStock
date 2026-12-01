$ErrorActionPreference = 'Stop'
$base = Join-Path $env:LOCALAPPDATA 'GymStock'
$url = 'http://127.0.0.1:8080'
$mutex = New-Object System.Threading.Mutex($false, 'Local\GymStockInicio')

function Disponible {
    try {
        $respuesta = Invoke-RestMethod "$url/api/productos/ranking" -TimeoutSec 2
        return $null -ne $respuesta
    } catch {
        return $false
    }
}

if (!$mutex.WaitOne(0)) { return }
try {
    if (!(Disponible)) {
        $jar = Join-Path $PSScriptRoot 'target\gymstock-1.0.0.jar'
        if (!(Test-Path $jar)) { throw 'Compile el JAR siguiendo README.md.' }
        $datos = Join-Path $base 'gymdb'
        if (!(Test-Path "$datos\auto.cnf")) { throw 'No se encuentra la instalacion MySQL local. Consulte README.md.' }
        $secreto = Import-Clixml (Join-Path $base 'gym-dev.xml')
        $env:SPRING_PROFILES_ACTIVE = 'local'
        $env:ADMIN_PASSWORD = '123'
        $env:ADMIN_USER = 'admin'
        $env:DB_PASSWORD = ([pscredential]::new('gymstock', $secreto.db)).GetNetworkCredential().Password
        $env:DB_USER = 'gymstock'
        $env:DB_URL = 'jdbc:mysql://127.0.0.1:33316/gymstock?allowPublicKeyRetrieval=true&sslMode=DISABLED&connectionTimeZone=America/Bogota'
        $env:SERVER_ADDRESS = '127.0.0.1'
        $env:PORT = '8080'
        if (!(Get-NetTCPConnection -State Listen -LocalPort 33316 -ErrorAction SilentlyContinue)) {
            $mysql = Join-Path $base 'mysql\bin\mysqld.exe'
            $proceso = Start-Process $mysql -ArgumentList '--no-defaults', "--datadir=`"$datos`"", '--port=33316', '--bind-address=127.0.0.1', '--mysqlx=0' -PassThru -WindowStyle Hidden
            $limite = (Get-Date).AddSeconds(60)
            while (!(Get-NetTCPConnection -State Listen -LocalPort 33316 -ErrorAction SilentlyContinue)) {
                if ($proceso.HasExited -or (Get-Date) -gt $limite) { throw 'No se pudo iniciar MySQL.' }
                Start-Sleep -Milliseconds 500
            }
        }
        if (Get-NetTCPConnection -State Listen -LocalPort 8080 -ErrorAction SilentlyContinue) { throw 'El puerto 8080 esta ocupado.' }
        $app = Start-Process java -ArgumentList '-jar', "`"$jar`"" -PassThru -WindowStyle Hidden -RedirectStandardOutput "$base\aplicacion.log" -RedirectStandardError "$base\errores.log"
        $limite = (Get-Date).AddSeconds(90)
        while (!(Disponible)) {
            if ($app.HasExited -or (Get-Date) -gt $limite) { throw "Revise los registros en $base." }
            Start-Sleep -Milliseconds 500
        }
    }
    Start-Process $url
} finally {
    $mutex.ReleaseMutex()
    $mutex.Dispose()
}
