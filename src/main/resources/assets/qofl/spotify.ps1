# Run by Spotify.java through -Command, so no double quotes in this file.
# Prints one base64 JSON line a second; base64 keeps the console code page away from song titles.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime, System.Drawing
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$asTask = [WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
	$_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
} | Select-Object -First 1
# PowerShell cannot pick this overload for a WinRT object by itself.
[void][Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime]
$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [Type[]]@([Windows.Storage.Streams.IInputStream]))
function Wait-Async($operation, $type) {
	$task = $asTask.MakeGenericMethod($type).Invoke($null, @($operation))
	if (-not $task.Wait(5000)) { throw 'timeout' }
	$task.Result
}
$manager = Wait-Async ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
$sentCover = ''

while (Get-Process -Id $gamePid -ErrorAction SilentlyContinue) {
	$out = @{}
	try {
		$session = $manager.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*spotify*' } | Select-Object -First 1
		if ($session) {
			$song = Wait-Async ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
			$time = $session.GetTimelineProperties()
			$playing = $session.GetPlaybackInfo().PlaybackStatus -eq 'Playing'
			$position = $time.Position.TotalMilliseconds
			# Spotify only reports the position now and then.
			if ($playing) { $position += ([DateTimeOffset]::Now - $time.LastUpdatedTime).TotalMilliseconds }
			$out = @{ title = $song.Title; artist = $song.Artist; playing = $playing; position = [long]$position; duration = [long]$time.EndTime.TotalMilliseconds }
			$cover = ''
			if ($song.Thumbnail) {
				$source = Wait-Async ($song.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
				$stream = $asStream.Invoke($null, @($source))
				$image = [System.Drawing.Image]::FromStream($stream)
				$small = New-Object System.Drawing.Bitmap $image, 64, 64
				$png = New-Object System.IO.MemoryStream
				$small.Save($png, [System.Drawing.Imaging.ImageFormat]::Png)
				$cover = [Convert]::ToBase64String($png.ToArray())
				$small.Dispose(); $image.Dispose(); $stream.Dispose()
			}
			# Compared by content, because the cover can arrive later than the title.
			if ($cover -ne $sentCover) { $out.cover = $cover; $sentCover = $cover }
		}
	} catch { [Console]::Error.WriteLine($_) }
	[Console]::Out.WriteLine([Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes((ConvertTo-Json $out -Compress))))
	Start-Sleep -Seconds 1
}
