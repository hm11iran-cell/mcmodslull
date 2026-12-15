@echo off
if not exist dist mkdir dist
for %%T in (1.21.11 26.1.2 26.2 26.3) do (
  echo === building for Minecraft %%T ===
  call gradlew.bat clean build -Ptarget=%%T || exit /b 1
  for %%F in (combo-assist\build\libs\*.jar hunger-tags\build\libs\*.jar) do (
    echo %%F | findstr /v "sources" >nul && copy /y %%F dist\ >nul
  )
)
echo Done. Jars are in dist
