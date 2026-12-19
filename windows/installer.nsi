Unicode true
!include "MUI2.nsh"
!include "x64.nsh"
!include "LogicLib.nsh"
!include "FileFunc.nsh"
Name "TermKite · 学期风筝"
OutFile "..\release\TermKite-${VERSION}-Windows-x64-Setup.exe"
InstallDir "$LOCALAPPDATA\Programs\TermKite"
RequestExecutionLevel user
SetCompressor /SOLID zlib
Icon "shelf.ico"
UninstallIcon "shelf.ico"
BrandingText "TermKite  ${VERSION}"
VIProductVersion "1.1.0.21"
VIAddVersionKey "ProductName" "TermKite"
VIAddVersionKey "FileDescription" "TermKite 学期风筝 Windows x64 安装程序"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "Copyright 2026 TermKite contributors"
!define MUI_ICON "shelf.ico"
!define MUI_UNICON "shelf.ico"
!define MUI_WELCOMEPAGE_TITLE "欢迎使用 TermKite"
!define MUI_WELCOMEPAGE_TEXT "随手收下课件和通知，整理作业，离线找到提交稿。$\r$\n$\r$\n程序安装在当前用户的应用目录。再次安装前请退出 TermKite，资料库将保持不变。$\r$\n$\r$\n本机如已安装 Microsoft Edge WebView2 运行时，无需联网即可开始使用。"
!define MUI_FINISHPAGE_RUN "$INSTDIR\TermKite.exe"
!define MUI_FINISHPAGE_RUN_TEXT "打开 TermKite"
!define MUI_UNCONFIRMPAGE_TEXT_TOP "将移除 TermKite 应用及快捷方式。用户资料保留在本机。"
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "SimpChinese"
Var Portable
!define UKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\TermKiteBookcase"
!define EDGEKEY "Software\Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}"
Function .onInit
  ${IfNot} ${RunningX64}
    MessageBox MB_OK|MB_ICONSTOP "TermKite 需要 64 位 Windows。"
    Abort
  ${EndIf}
  ${GetParameters} $0
  ClearErrors
  ${GetOptions} $0 "/PORTABLE" $1
  ${IfNot} ${Errors}
    StrCpy $Portable "yes"
  ${EndIf}
FunctionEnd
Section "TermKite"
  SetShellVarContext current
  SetRegView 32
  ReadRegStr $0 HKLM "${EDGEKEY}" "pv"
  ${If} $0 == ""
    ReadRegStr $0 HKCU "${EDGEKEY}" "pv"
  ${EndIf}
  ${If} $0 == ""
  ${OrIf} $0 == "0.0.0.0"
    MessageBox MB_YESNO|MB_ICONQUESTION "需要微软 WebView2 运行时才能显示界面。现在联网运行微软官方安装程序吗？选择否将只安装 TermKite。" /SD IDNO IDNO skipWeb
    InitPluginsDir
    SetOutPath "$PLUGINSDIR"
    File "..\work\dl\WebView2Bootstrapper.exe"
    ExecWait '"$PLUGINSDIR\WebView2Bootstrapper.exe" /silent /install' $1
    ${If} $1 != 0
      MessageBox MB_OK|MB_ICONEXCLAMATION "运行时未安装成功。请在安装 WebView2 后启动 TermKite。" /SD IDOK
    ${EndIf}
  ${EndIf}
  skipWeb:
  SetRegView 64
  SetOutPath "$INSTDIR"
  SetOverwrite on
  File /r "..\work\desktop\*"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  ${If} $Portable != "yes"
    CreateShortcut "$SMPROGRAMS\TermKite.lnk" "$INSTDIR\TermKite.exe"
    CreateShortcut "$DESKTOP\TermKite.lnk" "$INSTDIR\TermKite.exe"
    WriteRegStr HKCU "${UKEY}" "DisplayName" "TermKite · 学期风筝"
    WriteRegStr HKCU "${UKEY}" "Publisher" "TermKite contributors"
    WriteRegStr HKCU "${UKEY}" "DisplayVersion" "${VERSION}"
    WriteRegStr HKCU "${UKEY}" "DisplayIcon" "$INSTDIR\TermKite.exe"
    WriteRegStr HKCU "${UKEY}" "InstallLocation" "$INSTDIR"
    WriteRegStr HKCU "${UKEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
    WriteRegDWORD HKCU "${UKEY}" "NoModify" 1
    WriteRegDWORD HKCU "${UKEY}" "NoRepair" 1
  ${EndIf}
SectionEnd
Section "Uninstall"
  SetShellVarContext current
  SetRegView 64
  ReadRegStr $0 HKCU "${UKEY}" "InstallLocation"
  ${If} $0 == "$INSTDIR"
    Delete "$SMPROGRAMS\TermKite.lnk"
    Delete "$DESKTOP\TermKite.lnk"
    DeleteRegKey HKCU "${UKEY}"
  ${EndIf}
  !include "..\work\remove-files.nsh"
  Delete "$INSTDIR\Uninstall.exe"
  RMDir "$INSTDIR"
SectionEnd
