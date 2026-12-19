using System;
using System.IO;
using System.Diagnostics;
using System.Collections.Generic;
using System.Text;
using System.Threading;
using System.Web.Script.Serialization;
using System.Windows.Forms;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;
using Dict = System.Collections.Generic.Dictionary<string,object>;

namespace ShelfDesktop {
    class Shelf : Form {
        const string Origin="https://shelf.invalid/";
        readonly string home, app;
        readonly WebView2 browser = new WebView2();
        readonly JavaScriptSerializer json = new JavaScriptSerializer { MaxJsonLength=134217728, RecursionLimit=100 };
        readonly Dictionary<int,string> launch = new Dictionary<int,string>();
        Process worker;
        StreamWriter pipe;
        bool closing;
        readonly Color paper = Color.FromArgb(251,249,242);
        [DllImport("dwmapi.dll")] static extern int DwmSetWindowAttribute(IntPtr hwnd,int attribute,ref int value,int size);
        void ApplyPaper(bool night){
            BackColor=night?Color.FromArgb(18,35,48):paper;
            browser.DefaultBackgroundColor=BackColor;
            int dark=night?1:0;
            // A system-managed title bar is still usable on releases without this attribute.
            try { DwmSetWindowAttribute(Handle,20,ref dark,sizeof(int)); }
            catch(DllNotFoundException) {} catch(EntryPointNotFoundException) {}
        }
        [DllImport("user32.dll")] static extern bool SetForegroundWindow(IntPtr hwnd);
        [DllImport("user32.dll")] static extern bool ShowWindow(IntPtr hwnd,int nCmdShow);
        [STAThread] static void Main(string[] args) {
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            string home=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Shelf","Library");
            if(args.Length==2 && args[0]=="--library") home=Path.GetFullPath(args[1]);
            bool own;
            using(Mutex mutex=new Mutex(true,@"Local\Shelf-v1-"+home.ToLowerInvariant().GetHashCode().ToString("x8"),out own)){
                if(!own) {
                    foreach(var p in Process.GetProcessesByName("TermKite"))if(p.MainWindowHandle!=IntPtr.Zero){
                        if(p.MainWindowTitle=="TermKite · 学期风筝"){ShowWindow(p.MainWindowHandle,9);SetForegroundWindow(p.MainWindowHandle);break;}
                    }
                    return;
                }
                Application.Run(new Shelf(home));
                mutex.ReleaseMutex();
            }
        }
        Shelf(string path) {
            home=path;app=AppDomain.CurrentDomain.BaseDirectory;
            Text="TermKite · 学期风筝";Icon=Icon.ExtractAssociatedIcon(Application.ExecutablePath);
            BackColor=paper;StartPosition=FormStartPosition.CenterScreen;
            Rectangle area=Screen.PrimaryScreen.WorkingArea;
            float scale;using(Graphics g=CreateGraphics())scale=g.DpiX/96f;
            Size=new Size(Math.Min((int)(1320*scale),area.Width-50),Math.Min((int)(850*scale),area.Height-52));
            MinimumSize=new Size((int)(720*scale),(int)(510*scale));
            browser.DefaultBackgroundColor=paper;browser.Dock=DockStyle.Fill;Controls.Add(browser);
            Load+=Start;
            FormClosing+=delegate{
                closing=true;
                if(pipe!=null)try{pipe.Close();}catch{}
            };
        }
        async void Start(object sender,EventArgs e){
            try{
                Directory.CreateDirectory(home);
                var cfg=new ProcessStartInfo(Path.Combine(app,@"runtime\bin\java.exe"),
                    "-Djava.awt.headless=true -Dfile.encoding=UTF-8 -Xmx768m -cp \"lib/*\" cn.shelf.Desktop \""+home.TrimEnd('\\')+"\"");
                cfg.WorkingDirectory=app;cfg.UseShellExecute=false;cfg.CreateNoWindow=true;
                cfg.RedirectStandardInput=true;cfg.RedirectStandardOutput=true;cfg.RedirectStandardError=true;
                cfg.StandardOutputEncoding=new UTF8Encoding(false);cfg.StandardErrorEncoding=new UTF8Encoding(false);
                worker=new Process();worker.StartInfo=cfg;worker.EnableRaisingEvents=true;
                worker.OutputDataReceived+=delegate(object o,DataReceivedEventArgs msg){
                    if(msg.Data!=null&&!closing)try{BeginInvoke(new Action<string>(Receive),msg.Data);}catch{}
                };
                worker.ErrorDataReceived+=delegate(object o,DataReceivedEventArgs msg){
                    if(msg.Data!=null && Environment.GetEnvironmentVariable("SHELF_DIAGNOSTICS")=="1")
                        try{File.AppendAllText(Path.Combine(home,"diagnostics.log"),msg.Data+"\r\n");}catch{}
                };
                worker.Exited+=delegate{if(!closing)try{BeginInvoke(new Action(delegate{
                    if(!closing)Fail("本机资料库进程已关闭。请确认没有同时打开同一资料库，检查磁盘空间后再启动。");
                }));}catch{}};
                worker.Start();worker.BeginOutputReadLine();worker.BeginErrorReadLine();
                pipe=new StreamWriter(worker.StandardInput.BaseStream,new UTF8Encoding(false));pipe.AutoFlush=true;
                var env=await CoreWebView2Environment.CreateAsync(null,Path.Combine(home,"webview"));
                await browser.EnsureCoreWebView2Async(env);
                var web=browser.CoreWebView2;
                web.SetVirtualHostNameToFolderMapping("shelf.invalid",Path.Combine(app,"web"),CoreWebView2HostResourceAccessKind.DenyCors);
                web.Settings.AreDefaultContextMenusEnabled=false;web.Settings.AreDevToolsEnabled=false;
                web.Settings.AreHostObjectsAllowed=false;web.Settings.IsStatusBarEnabled=false;
                web.Settings.IsPasswordAutosaveEnabled=false;web.Settings.IsGeneralAutofillEnabled=false;
                web.Settings.IsZoomControlEnabled=true;
                web.NavigationStarting+=delegate(object from,CoreWebView2NavigationStartingEventArgs n){
                    if(!n.Uri.StartsWith(Origin,StringComparison.Ordinal))n.Cancel=true;
                };
                web.NewWindowRequested+=delegate(object from,CoreWebView2NewWindowRequestedEventArgs n){n.Handled=true;};
                web.PermissionRequested+=delegate(object from,CoreWebView2PermissionRequestedEventArgs n){n.State=CoreWebView2PermissionState.Deny;};
                web.WebMessageReceived+=OnMessage;web.Navigate(Origin+"index.html");
            }catch(WebView2RuntimeNotFoundException){Fail("需要 Microsoft Edge WebView2 运行时。请安装微软官方 Evergreen WebView2 Runtime 后重新打开 TermKite。");}
            catch(Exception ex){Fail("无法启动 TermKite。\r\n"+ex.Message);}
        }
        void Fail(string msg){MessageBox.Show(this,msg,"TermKite",MessageBoxButtons.OK,MessageBoxIcon.Warning);Close();}
        string Str(Dict args,string k){return args.ContainsKey(k)?Convert.ToString(args[k]):"";}
        void Reply(int seq,object value,string error){
            browser.CoreWebView2.PostWebMessageAsJson(json.Serialize(new {seq=seq,value=value,error=error}));
        }
        void Receive(string line){
            if(closing||browser.CoreWebView2==null)return;
            try{
                if(launch.Count==0){browser.CoreWebView2.PostWebMessageAsJson(line);return;}
                var r=json.Deserialize<Dict>(line);int seq=Convert.ToInt32(r["seq"]);
                if(!launch.ContainsKey(seq)){browser.CoreWebView2.PostWebMessageAsJson(line);return;}
                string task=launch[seq];launch.Remove(seq);
                if(r.ContainsKey("error")){browser.CoreWebView2.PostWebMessageAsJson(line);return;}
                string path=Str(r,"value");
                try{
                    if(task=="showSource"){
                        Process.Start(new ProcessStartInfo("explorer.exe","/select,\""+path+"\""){UseShellExecute=true});
                    }else if(task=="link"){
                        Uri dto=new Uri(path,UriKind.Absolute);
                        if((dto.Scheme!="https"&&dto.Scheme!="http")||dto.UserInfo!="")throw new Exception("链接不安全");
                        Process.Start(new ProcessStartInfo(dto.AbsoluteUri){UseShellExecute=true});
                    }else{
                        if(!Regex.IsMatch(Path.GetExtension(path),@"^\.(pdf|txt|md|rtf|csv|tsv|docx?|xlsx?|pptx?|odt|ods|odp|jpe?g|png|gif|webp|bmp|heic|tiff?|mp3|m4a|mp4|mov|wav|zip|7z|epub)$",RegexOptions.IgnoreCase))
                            throw new Exception("此格式仅支持导出，请在确认来源后自行打开");
                        Process.Start(new ProcessStartInfo(path){UseShellExecute=true});
                    }
                    Reply(seq,true,null);
                }catch(Exception ex){Reply(seq,null,"无法打开。"+ex.Message);}
            }catch(Exception){/* ignore non-protocol runtime diagnostics */}
        }
        void Send(int seq,string op,Dict args){pipe.WriteLine(json.Serialize(new {seq=seq,op=op,args=args}));}
        void OnMessage(object sender,CoreWebView2WebMessageReceivedEventArgs e){
            if(!e.Source.StartsWith(Origin,StringComparison.Ordinal))return;
            int seq=0;
            try{
                var msg=json.Deserialize<Dict>(e.WebMessageAsJson);
                seq=Convert.ToInt32(msg["seq"]);var args=(Dict)msg["args"];string op=Str(msg,"op");
                switch(op){
                    case "appearance":
                        ApplyPaper(args.ContainsKey("night") && args["night"] is bool && (bool)args["night"]);
                        Reply(seq,true,null);return;
                    case "pick":case "photo":case "restore":
                        using(var d=new OpenFileDialog()){
                            d.Title=op=="restore"?"选择 TermKite 备份":"收进 TermKite";d.Multiselect=op!="restore";
                            d.Filter=op=="restore"?"TermKite 备份|*.zip|所有文件|*.*":"所有文件|*.*";
                            if(d.ShowDialog(this)!=DialogResult.OK){Reply(seq,false,null);return;}
                            if(op=="restore")args["path"]=d.FileName;
                            else{op="disk";args["paths"]=d.FileNames;}
                        }break;
                    case "drop":{
                        var paths=new List<string>();
                        foreach(object item in e.AdditionalObjects){var file=item as CoreWebView2File;if(file!=null)paths.Add(file.Path);}
                        if(paths.Count==0)throw new Exception("没有读到文件，试试选择文件");
                        op="disk";args["paths"]=paths;break;
                    }
                    case "folders":{
                        string[] dirs=FolderPicker.Choose(Handle);
                        if(dirs.Length==0){Reply(seq,false,null);return;}
                        for(int i=0;i<dirs.Length;i++){
                            args["path"]=dirs[i];Send(i==dirs.Length-1?seq:-1,"rootAdd",args);
                        }
                        return;
                    }
                    case "backup":case "export":case "save":
                        using(var d=new SaveFileDialog()){
                            d.Title=op=="backup"?"保存完整备份":"导出到…";
                            string name=Path.GetFileName(Str(args,"name"));
                            foreach(char c in Path.GetInvalidFileNameChars())name=name.Replace(c,'_');
                            if(name.Length>84){
                                string suffix=Path.GetExtension(name);
                                if(suffix.Length>17)suffix="";
                                name=name.Substring(0,65)+"…"+suffix;
                            }
                            if(op=="save"&&Regex.IsMatch(name,@"\.(lnk|url|bat|cmd|exe|msi|hta|js|ps1|scr|com|vbs|reg|cpl|dll|jar|chm|scf)$",RegexOptions.IgnoreCase))name+=".bin";
                            d.FileName=op=="backup"?"TermKite-"+DateTime.Now.ToString("yyyyMMdd-HHmmss")+".shelf.zip":op=="save"?name:name+".zip";
                            d.Filter=op=="save"?(name.EndsWith(".ics",StringComparison.OrdinalIgnoreCase)?"日历文件|*.ics":"所有文件|*.*"):"ZIP 压缩包|*.zip";
                            if(d.ShowDialog(this)!=DialogResult.OK){Reply(seq,false,null);return;}
                            args["path"]=d.FileName;
                        }break;
                    case "open":case "source":case "showSource":case "link":
                        launch[seq]=op;op=op=="open"?"copyPath":op=="link"?"webAddress":"sourcePath";break;
                    case "paste":Reply(seq,Clipboard.ContainsText()?Clipboard.GetText():"",null);return;
                    case "clipboard":Clipboard.SetText(Str(args,"text"));Reply(seq,true,null);return;
                    case "credits":Process.Start("explorer.exe","\""+Path.Combine(app,"credits")+"\"");Reply(seq,true,null);return;
                    case "disk":case "rootAdd":case "copyPath":case "sourcePath":case "webAddress":throw new Exception("该操作需要系统选择器");
                }
                Send(seq,op,args);
            }catch(Exception ex){Reply(seq,null,ex.Message);}
        }
    }
    static class FolderPicker {
        [ComImport,Guid("DC1C5A9C-E88A-4DDE-A5A1-60F82A20AEF7")] class Dialog {}
        [ComImport,Guid("D57C7288-D4AD-4768-BE02-9D969532D960"),InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
        interface IOpen{
            [PreserveSig]int Show(IntPtr owner);
            void A();void B();void C();void D();void E();
            void SetOptions(uint opts);void GetOptions(out uint opts);
            void H();void I();void J();void K();void L();void M();
            void SetTitle([MarshalAs(UnmanagedType.LPWStr)]string title);
            void O();void P();void Q();void R();void S();void T();void U();void V();void W();
            void GetResults(out IItems items);void X();
        }
        [ComImport,Guid("B63EA76D-1F85-456F-A19C-48159EFA858B"),InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
        interface IItems{
            void A();void B();void C();void D();void GetCount(out uint n);void GetItemAt(uint i,out IItem item);
        }
        [ComImport,Guid("43826D1E-E718-42EE-BC55-A1E261C37BFE"),InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
        interface IItem{
            void A();void B();void GetDisplayName(uint sigdn,[MarshalAs(UnmanagedType.LPWStr)]out string path);
        }
        public static string[] Choose(IntPtr owner){
            var d=(IOpen)new Dialog();
            try{
                uint opts;d.GetOptions(out opts);d.SetOptions(opts|0x20|0x40|0x200);d.SetTitle("选择资料目录 · 可按住 Ctrl 多选");
                if(d.Show(owner)!=0)return new string[0];
                IItems items;d.GetResults(out items);uint count;items.GetCount(out count);
                var output=new List<string>();
                for(uint i=0;i<count;i++){IItem item;items.GetItemAt(i,out item);string s;item.GetDisplayName(0x80058000,out s);output.Add(s);Marshal.ReleaseComObject(item);}
                Marshal.ReleaseComObject(items);return output.ToArray();
            }finally{Marshal.ReleaseComObject(d);}
        }
    }
}
