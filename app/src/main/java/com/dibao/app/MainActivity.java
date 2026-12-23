// 文件：app/src/main/java/com/dibao/application/MainActivity.java
package com.dibao.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.widget.ScrollView;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.TrafficStats;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebChromeClient.FileChooserParams;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceError;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebView.HitTestResult;
import android.webkit.WebViewClient;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity {

    private static final int MENU_DOWNLOAD = 1;
    private static final int MENU_HISTORY = 2;
    private static final int MENU_SEARCH_ENGINE = 3;
    private static final int MENU_URL_TEST = 5;
    private static final int MENU_AD_OVERLAY = 6;
    private static final int MENU_BOOKMARK = 7;
    private static final int MENU_BOOKMARKS = 8;
    private static final int MENU_ELEMENT_BLOCK = 9;
    private static final int MENU_INCOGNITO = 10;
    private static final int MENU_CLEAR_SITE_BLOCK = 11;
    private static final int MENU_SITE_PERMISSION = 12;
    private static final int MENU_MEDIA = 14;
    private static final int MENU_DESKTOP = 15;
    private static final int MENU_FIND = 16;
    private static final int MENU_DOWNLOAD_SETTINGS = 19;
    private static final int MENU_CLEAR_SITE_DATA = 22;
    private static final int MENU_IMAGE_EXTRACT = 23;
    private static final int MENU_SET_HOME = 24;
    private static final int MENU_RESET_HOME = 25;

    private static final int REQ_SITE_PERM = 1001;
    private static final int REQ_NOTIF_PERM = 1002;
    private static final int REQ_FILE_CHOOSER = 1003;

    private static final String PREFS_NAME = "dibao_browser";
    private static final String PREF_DESKTOP = "desktop_mode";
    private static final String PREF_SESSION = "session_urls";
    private static final String PREF_SESSION_INDEX = "session_index";
    private static final String PREF_THREADS = "download_threads";
    private static final String PREF_HOME = "custom_home";

    /** 页面内清理存储/缓存的 JS（localStorage / sessionStorage / IndexedDB / CacheStorage / ServiceWorker） */
    private static final String CLEAR_PAGE_STORAGE_JS =
        "(function(){"
        + "try{localStorage.clear();}catch(e){}"
        + "try{sessionStorage.clear();}catch(e){}"
        + "try{if(indexedDB&&indexedDB.databases){indexedDB.databases().then(function(dbs){for(var i=0;i<dbs.length;i++){try{indexedDB.deleteDatabase(dbs[i].name);}catch(e){}}});}}catch(e){}"
        + "try{if(window.caches){caches.keys().then(function(ks){for(var i=0;i<ks.length;i++){try{caches.delete(ks[i]);}catch(e){}}});}}catch(e){}"
        + "try{if(navigator.serviceWorker){navigator.serviceWorker.getRegistrations().then(function(rs){for(var i=0;i<rs.length;i++){try{rs[i].unregister();}catch(e){}}});}}catch(e){}"
        + "})()";

    /** 收集页面图片地址的 JS（img 各项属性 + 元素背景图），最多 200 张 */
    private static final String IMAGE_EXTRACT_JS =
        "(function(){var out=[],seen={};"
        + "function add(u){if(!u)return;u=(''+u).trim();if(u.indexOf('http')!==0)return;if(seen[u])return;seen[u]=1;out.push(u);}"
        + "function strip(u){while(u.length&&(u.charCodeAt(0)===34||u.charCodeAt(0)===39||u.charCodeAt(0)===32))u=u.substring(1);"
        + "while(u.length&&(u.charCodeAt(u.length-1)===34||u.charCodeAt(u.length-1)===39||u.charCodeAt(u.length-1)===32))u=u.substring(0,u.length-1);return u;}"
        + "var imgs=document.getElementsByTagName('img');"
        + "for(var i=0;i<imgs.length&&out.length<200;i++){var im=imgs[i];"
        + "add(im.currentSrc);add(im.getAttribute('src'));add(im.getAttribute('data-src'));add(im.getAttribute('data-original'));add(im.getAttribute('data-lazy-src'));"
        + "var ss=im.getAttribute('srcset');if(ss){add(ss.split(',')[0].trim().split(' ')[0]);}}"
        + "var all=document.getElementsByTagName('*');"
        + "for(var j=0;j<all.length&&j<3000&&out.length<200;j++){"
        + "var bg='';try{bg=getComputedStyle(all[j]).backgroundImage;}catch(e){}"
        + "if(bg&&bg!=='none'){var k=bg.indexOf('url(');if(k>=0){var e=bg.indexOf(')',k);if(e>k){add(strip(bg.substring(k+4,e)));}}}}"
        + "return out.join('\\n');})()";

    /** 桌面版 UA：写死一个通用 Chrome 桌面 UA，仅用于让站点返回桌面版页面 */
    private static final String DESKTOP_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private static final int MAX_TABS = 8;
    private static final long EXIT_INTERVAL = 2000;
    private static final long STUCK_INTERVAL = 3000;
    private static final String HOME_URL = "file:///android_asset/home.html";
    private static final int MAX_HOME_BOOKMARKS = 12;
    private static final int MAX_HOME_HISTORY = 8;

    private EditText urlInput;
    private ImageButton goButton;
    private ImageButton btnHome;
    private ImageButton btnBack;
    private ImageButton btnForward;
    private ImageButton btnRefresh;
    private ImageButton btnMenu;
    private ProgressBar progressBar;
    private ImageButton btnTabs;
    private FrameLayout webViewContainer;
    private FrameLayout adOverlayLayer;
    private WebView webView;
    private TextView networkMonitor;
    private ValueCallback<Uri[]> filePathCallback;

    private SharedPreferences prefs;
    private boolean desktopMode = false;
    private String defaultUa;

    private final List<WebView> tabs = new ArrayList<>();
    private final Map<WebView, MediaSniffer> sniffers = new HashMap<>();
    private int currentTabIndex = -1;

    private HistoryDbHelper historyDbHelper;
    private SearchEngineManager searchEngineManager;
    private BookmarkManager bookmarkManager;
    private ElementBlockManager elementBlockManager;
    private SitePermissionManager sitePermissionManager;

    private String pendingPermHost;
    private String pendingPermName;
    private CompoundButton pendingPermSwitch;

    private long lastRxBytes = 0;
    private long lastTxBytes = 0;
    private long lastTimeStamp = 0;
    private boolean isMonitoring = false;
    private Runnable speedTask;
    private Runnable pingTask;
    private boolean isLoading = false;
    private boolean adOverlayEnabled = false;
    private boolean elementBlockPicking = false;
    private boolean incognito = false;
    private int currentPing = -1;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private long lastBackTime = 0;
    private String lastBackUrl = null;
    private String lastErrorUrl = null;
    private long lastErrorTime = 0;
    private static final long LOAD_TIMEOUT = 20000;
    private String loadingUrl;
    private final Runnable loadTimeoutTask = () -> {
        if (webView != null && isLoading && loadingUrl != null) {
            handlePageError(webView, loadingUrl, true);
        }
    };
    private long lastBackPressTime = 0;
    private int backStuckCount = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // 关闭 StrictMode，防止 AIDE 打包的应用在请求网络时原生崩溃
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.GINGERBREAD) {
            android.os.StrictMode.ThreadPolicy policy = new android.os.StrictMode.ThreadPolicy.Builder().permitAll().build();
            android.os.StrictMode.setThreadPolicy(policy);
            android.os.StrictMode.VmPolicy vmPolicy = new android.os.StrictMode.VmPolicy.Builder().build();
            android.os.StrictMode.setVmPolicy(vmPolicy);
        }

        LogUtil.init();
        LogUtil.log("====== 应用启动 ======");

        urlInput = findViewById(R.id.urlInput);
        goButton = findViewById(R.id.goButton);
        btnHome = findViewById(R.id.btnHome);
        btnBack = findViewById(R.id.btnBack);
        btnForward = findViewById(R.id.btnForward);
        btnRefresh = findViewById(R.id.btnRefresh);
        btnMenu = findViewById(R.id.btnMenu);
        progressBar = findViewById(R.id.progressBar);
        btnTabs = findViewById(R.id.btnTabs);
        webViewContainer = findViewById(R.id.webViewContainer);
        adOverlayLayer = findViewById(R.id.adOverlayLayer);
        networkMonitor = findViewById(R.id.networkMonitor);

        historyDbHelper = new HistoryDbHelper(this);
        searchEngineManager = SearchEngineManager.getInstance(this);
        bookmarkManager = BookmarkManager.getInstance(this);
        elementBlockManager = ElementBlockManager.getInstance(this);
        sitePermissionManager = SitePermissionManager.getInstance(this);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        desktopMode = prefs.getBoolean(PREF_DESKTOP, false);

        newTab(null);
        initListeners();
        updateNavButtons();
        handleIntent(getIntent());
        if (savedInstanceState == null) {
            maybePromptRestore();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        startNetworkMonitoring();
    }

    @Override
    protected void onPause() {
        saveSession();
        stopNetworkMonitoring();
        super.onPause();
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        if (intent.hasExtra("load_url")) {
            String url = intent.getStringExtra("load_url");
            if (!TextUtils.isEmpty(url)) {
                urlInput.setText(url);
                webView.loadUrl(url);
            }
        }
        if (intent.hasExtra("switch_tab")) {
            switchTab(intent.getIntExtra("switch_tab", 0));
        }
        if (intent.hasExtra("close_tab")) {
            closeTab(intent.getIntExtra("close_tab", 0));
        }
        if (intent.getBooleanExtra("new_tab", false)) {
            newTab(null);
            Toast.makeText(this, R.string.tip_new_tab, Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebView(final WebView wv) {
        LogUtil.log("配置 WebView");
        WebSettings settings = wv.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setCacheMode(incognito ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setGeolocationEnabled(true);
        settings.setUserAgentString(desktopMode ? DESKTOP_UA : baseUserAgent());
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setAllowContentAccess(false);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }

        // Android 8+ 默认拒绝第三方 Cookie，Cloudflare 人机验证跑在第三方 iframe 里需要放开；无痕下则一律不吃 Cookie
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(!incognito);
        cookieManager.setAcceptThirdPartyCookies(wv, !incognito);

        final MediaSniffer sniffer = new MediaSniffer();
        sniffers.put(wv, sniffer);

        final WebBridge bridge = new WebBridge(wv);
        wv.addJavascriptInterface(bridge, "DiBaoBridge");

        wv.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    return handleNavigation(view, request.getUrl().toString());
                }

                /** 只记录不拦截：这个回调在后台线程对每个资源都调一次，必须保持轻量 */
                @Override
                public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                    if (request != null && request.getUrl() != null) {
                        sniffer.add(request.getUrl().toString());
                    }
                    return null;
                }

                /** API 21~23 走这个旧重载，不补上的话风险拦截在旧机器上不会生效 */
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, String url) {
                    return handleNavigation(view, url);
                }

                @Override
                public void onPageStarted(WebView view, String url, Bitmap favicon) {
                    super.onPageStarted(view, url, favicon);
                    bridge.internalPage = isInternalUrl(url);
                    clearAdOverlay(view);
                    MediaSniffer sniffer = sniffers.get(view);
                    if (sniffer != null) sniffer.clear();
                    if (view == webView) {
                        urlInput.setText(isInternalUrl(url) ? "" : url);
                        setLoading(true);
                        updateNavButtons();
                        loadingUrl = url;
                        uiHandler.removeCallbacks(loadTimeoutTask);
                        uiHandler.postDelayed(loadTimeoutTask, LOAD_TIMEOUT);
                    }
                }

                @Override
                public void onPageFinished(WebView view, String url) {
                    super.onPageFinished(view, url);
                    bridge.internalPage = isInternalUrl(url);
                    if (!incognito && !isInternalUrl(url)) {
                        historyDbHelper.addHistory(url, view.getTitle());
                    }
                    injectBlockCss(view);
                    if (elementBlockPicking) {
                        injectElementPicker(view);
                    }
                    if (adOverlayEnabled && !isInternalUrl(url)) {
                        injectAdOverlay(view);
                    }
                    if (view == webView) {
                        setLoading(false);
                        updateNavButtons();
                        uiHandler.removeCallbacks(loadTimeoutTask);
                        loadingUrl = null;
                    }
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    super.onReceivedError(view, request, error);
                    if (request != null && request.isForMainFrame()) {
                        uiHandler.removeCallbacks(loadTimeoutTask);
                        handlePageError(view, request.getUrl().toString(), false);
                    }
                }

                /** API 21~22 走这个旧重载 */
                @Override
                public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                    super.onReceivedError(view, errorCode, description, failingUrl);
                    uiHandler.removeCallbacks(loadTimeoutTask);
                    handlePageError(view, failingUrl, false);
                }
            });

        wv.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    super.onProgressChanged(view, newProgress);
                    if (view != webView) return;
                    if (newProgress >= 100) {
                        progressBar.setVisibility(View.GONE);
                    } else {
                        progressBar.setVisibility(View.VISIBLE);
                        progressBar.setProgress(newProgress);
                        // 进度长时间不动才算卡住，每次进度变化就重置计时
                        uiHandler.removeCallbacks(loadTimeoutTask);
                        uiHandler.postDelayed(loadTimeoutTask, LOAD_TIMEOUT);
                    }
                }

                @Override
                public void onPermissionRequest(final PermissionRequest request) {
                    if (request == null) return;
                    String host = hostOf(request.getOrigin().toString());
                    ArrayList<String> granted = new ArrayList<>();
                    String[] resources = request.getResources();
                    for (int i = 0; i < resources.length; i++) {
                        String resource = resources[i];
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)
                                && sitePermissionManager.isAllowed(host, SitePermissionManager.PERM_CAM)) {
                            granted.add(resource);
                        } else if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)
                                && sitePermissionManager.isAllowed(host, SitePermissionManager.PERM_MIC)) {
                            granted.add(resource);
                        }
                    }
                    if (granted.isEmpty()) {
                        request.deny();
                        noteDeniedOnce(host, getString(R.string.site_perm_cam) + "/" + getString(R.string.site_perm_mic));
                    } else {
                        request.grant(granted.toArray(new String[granted.size()]));
                    }
                }

                @Override
                public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                    String host = hostOf(origin);
                    if (sitePermissionManager.isAllowed(host, SitePermissionManager.PERM_GEO)) {
                        callback.invoke(origin, true, false);
                    } else {
                        callback.invoke(origin, false, false);
                        noteDeniedOnce(host, getString(R.string.site_perm_geo));
                    }
                }

                @Override
                public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                    if (filePathCallback != null) {
                        filePathCallback.onReceiveValue(null);
                    }
                    filePathCallback = callback;

                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    String[] accept = params == null ? null : params.getAcceptTypes();
                    if (accept != null && accept.length > 0 && !TextUtils.isEmpty(accept[0])) {
                        intent.setType(mimeFromAccept(accept[0]));
                    }
                    if (params != null && params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                    }
                    try {
                        startActivityForResult(Intent.createChooser(intent, getString(R.string.title_file_chooser)),
                                               REQ_FILE_CHOOSER);
                    } catch (Exception e) {
                        LogUtil.log("打开文件选择器失败", e);
                        filePathCallback = null;
                        return false;
                    }
                    return true;
                }
            });

        wv.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) ->
            startDownload(url, userAgent, contentDisposition, mimetype));

        wv.setOnLongClickListener(v -> {
            HitTestResult result = wv.getHitTestResult();
            if (result == null) return false;
            int type = result.getType();
            String extra = result.getExtra();
            if (TextUtils.isEmpty(extra)) return false;
            if (type == HitTestResult.ANCHOR_TYPE || type == HitTestResult.SRC_ANCHOR_TYPE) {
                showLinkMenu(extra);
                return true;
            }
            if (type == HitTestResult.IMAGE_TYPE || type == HitTestResult.SRC_IMAGE_ANCHOR_TYPE) {
                showImageMenu(extra);
                return true;
            }
            return false;
        });
    }

    private void newTab(String url) {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, R.string.tip_max_tabs, Toast.LENGTH_SHORT).show();
            return;
        }
        WebView tab = new WebView(this);
        tab.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        tab.setVisibility(View.GONE);
        configureWebView(tab);
        webViewContainer.addView(tab);
        tabs.add(tab);
        switchTab(tabs.size() - 1);
        tab.loadUrl(TextUtils.isEmpty(url) ? homeUrl() : url);
    }

    private void switchTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        if (webView != null && currentTabIndex >= 0 && currentTabIndex < tabs.size()) {
            WebView previous = tabs.get(currentTabIndex);
            previous.setVisibility(View.GONE);
            previous.onPause();
        }
        currentTabIndex = index;
        webView = tabs.get(index);
        webView.setVisibility(View.VISIBLE);
        webView.onResume();
        webView.resumeTimers();

        String url = webView.getUrl();
        urlInput.setText(url == null || isInternalUrl(url) ? "" : url);
        setLoading(false);
        progressBar.setVisibility(View.GONE);
        updateNavButtons();
        clearAdOverlayViews();
        if (adOverlayEnabled && !isInternalUrl(url)) {
            injectAdOverlay(webView);
        }
        if (elementBlockPicking) {
            injectElementPicker(webView);
        }
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return;
        WebView target = tabs.get(index);
        boolean closingCurrent = (target == webView);

        tabs.remove(index);
        sniffers.remove(target);
        webViewContainer.removeView(target);
        target.stopLoading();
        target.loadUrl("about:blank");
        target.removeAllViews();
        target.destroy();

        if (closingCurrent) {
            webView = null;
            currentTabIndex = -1;
        } else if (index < currentTabIndex) {
            currentTabIndex--;
        }

        if (tabs.isEmpty()) {
            newTab(null);
        } else if (closingCurrent) {
            switchTab(Math.min(index, tabs.size() - 1));
        }
    }

    private void openTabsActivity() {
        ArrayList<String> titles = new ArrayList<>();
        ArrayList<String> urls = new ArrayList<>();
        for (WebView tab : tabs) {
            String title = tab.getTitle();
            String url = tab.getUrl();
            titles.add(TextUtils.isEmpty(title) ? "" : title);
            urls.add(url == null ? "" : url);
        }
        Intent intent = new Intent(this, TabsActivity.class);
        intent.putStringArrayListExtra("titles", titles);
        intent.putStringArrayListExtra("urls", urls);
        intent.putExtra("current", currentTabIndex);
        startActivity(intent);
    }

    private void initListeners() {
        LogUtil.log("初始化按钮监听");
        goButton.setOnClickListener(v -> loadUrlFromInput());

        urlInput.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER);
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE
                || actionId == EditorInfo.IME_ACTION_SEND || isEnter) {
                loadUrlFromInput();
                return true;
            }
            return false;
        });

        btnHome.setOnClickListener(v -> goHome());

        btnBack.setOnClickListener(v -> {
            if (webView.canGoBack()) webView.goBack();
        });

        btnForward.setOnClickListener(v -> {
            if (webView.canGoForward()) webView.goForward();
        });

        btnRefresh.setOnClickListener(v -> {
            if (isLoading) webView.stopLoading();
            else webView.reload();
        });

        btnMenu.setOnClickListener(v -> showMenu());

        btnTabs.setOnClickListener(v -> openTabsActivity());
    }

    private Dialog sheetDialog;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showMenu() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        sheetDialog = dialog;

        ScrollView scroll = new ScrollView(this);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackgroundResource(R.drawable.bg_sheet);
        int p = dp(14);
        sheet.setPadding(p, dp(10), p, p);

        TextView title = new TextView(this);
        title.setText("菜单");
        title.setTextColor(0xFF1A1D21);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(dp(4), dp(2), 0, dp(8));
        sheet.addView(title);

        String currentUrl = webView == null ? null : webView.getUrl();
        boolean bookmarked = currentUrl != null && bookmarkManager.contains(currentUrl);
        String host = currentHost();

        java.util.List<String> l1 = new ArrayList<>();
        java.util.List<Integer> i1 = new ArrayList<>();
        l1.add(bookmarked ? getString(R.string.action_bookmark_remove) : getString(R.string.action_bookmark_add));
        i1.add(MENU_BOOKMARK);
        l1.add(getString(R.string.action_bookmarks)); i1.add(MENU_BOOKMARKS);
        l1.add(getString(R.string.action_find)); i1.add(MENU_FIND);
        l1.add(desktopMode ? getString(R.string.action_desktop_on) : getString(R.string.action_desktop_off));
        i1.add(MENU_DESKTOP);
        l1.add(getString(R.string.action_image_extract)); i1.add(MENU_IMAGE_EXTRACT);
        l1.add(elementBlockPicking ? getString(R.string.action_element_block_on) : getString(R.string.action_element_block_off));
        i1.add(MENU_ELEMENT_BLOCK);
        if (host != null && !elementBlockManager.getRules(host).isEmpty()) {
            l1.add(getString(R.string.action_clear_site_block)); i1.add(MENU_CLEAR_SITE_BLOCK);
        }
        l1.add(getString(R.string.action_site_permission)); i1.add(MENU_SITE_PERMISSION);
        l1.add(getString(R.string.action_clear_site_data)); i1.add(MENU_CLEAR_SITE_DATA);
        l1.add(getString(R.string.action_set_home)); i1.add(MENU_SET_HOME);
        if (prefs.getString(PREF_HOME, null) != null) {
            l1.add(getString(R.string.action_reset_home)); i1.add(MENU_RESET_HOME);
        }
        addMenuSection(sheet, "页面", l1, i1);

        java.util.List<String> l2 = new ArrayList<>();
        java.util.List<Integer> i2 = new ArrayList<>();
        l2.add(getString(R.string.action_download)); i2.add(MENU_DOWNLOAD);
        l2.add(getString(R.string.action_download_settings)); i2.add(MENU_DOWNLOAD_SETTINGS);
        l2.add(getString(R.string.action_history)); i2.add(MENU_HISTORY);
        l2.add(getString(R.string.action_search_engine)); i2.add(MENU_SEARCH_ENGINE);
        l2.add(getString(R.string.action_media_extract)); i2.add(MENU_MEDIA);
        l2.add(getString(R.string.action_url_test)); i2.add(MENU_URL_TEST);
        l2.add(incognito ? getString(R.string.action_incognito_on) : getString(R.string.action_incognito_off));
        i2.add(MENU_INCOGNITO);
        l2.add(adOverlayEnabled ? getString(R.string.action_ad_overlay_on) : getString(R.string.action_ad_overlay_off));
        i2.add(MENU_AD_OVERLAY);
        addMenuSection(sheet, "工具", l2, i2);

        scroll.addView(sheet);
        dialog.setContentView(scroll);

        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.dimAmount = 0.35f;
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setAttributes(lp);
        }
        dialog.show();
    }

    private void addMenuSection(LinearLayout parent, String titleText, java.util.List<String> labels, java.util.List<Integer> ids) {
        TextView tv = new TextView(this);
        tv.setText(titleText);
        tv.setTextColor(0xFF8B94A3);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setPadding(dp(6), dp(8), 0, dp(4));
        parent.addView(tv);
        LinearLayout row = null;
        for (int i = 0; i < labels.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                parent.addView(row);
            }
            final int actionId = ids.get(i);
            Button b = new Button(this);
            b.setText(labels.get(i));
            b.setAllCaps(false);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            b.setTextColor(0xFF1A1D21);
            b.setSingleLine(true);
            b.setPadding(dp(4), 0, dp(4), 0);
            b.setMinimumWidth(0);
            b.setMinimumHeight(0);
            b.setBackgroundResource(R.drawable.bg_sheet_item);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
            lp.setMargins(dp(3), dp(3), dp(3), dp(3));
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (sheetDialog != null) sheetDialog.dismiss();
                    handleMenuAction(actionId);
                }
            });
            row.addView(b, lp);
        }
    }

    private void handleMenuAction(int id) {
        switch (id) {
            case MENU_DOWNLOAD:
                startActivity(new Intent(MainActivity.this, DownloadActivity.class));
                break;
            case MENU_HISTORY:
                startActivity(new Intent(MainActivity.this, HistoryActivity.class));
                break;
            case MENU_SEARCH_ENGINE:
                startActivity(new Intent(MainActivity.this, SearchEngineActivity.class));
                break;
            case MENU_URL_TEST:
                showUrlTestDialog();
                break;
            case MENU_AD_OVERLAY:
                toggleAdOverlay();
                break;
            case MENU_BOOKMARK:
                toggleBookmark();
                break;
            case MENU_BOOKMARKS:
                startActivity(new Intent(MainActivity.this, BookmarkActivity.class));
                break;
            case MENU_ELEMENT_BLOCK:
                toggleElementBlock();
                break;
            case MENU_INCOGNITO:
                toggleIncognito();
                break;
            case MENU_CLEAR_SITE_BLOCK:
                clearSiteBlock();
                break;
            case MENU_SITE_PERMISSION:
                showSitePermissionDialog();
                break;
            case MENU_MEDIA:
                showMediaExtract();
                break;
            case MENU_FIND:
                showFindDialog();
                break;
            case MENU_DESKTOP:
                toggleDesktopMode();
                break;
            case MENU_DOWNLOAD_SETTINGS:
                showDownloadSettingsDialog();
                break;
            case MENU_CLEAR_SITE_DATA:
                confirmClearSiteData();
                break;
            case MENU_IMAGE_EXTRACT:
                extractImages();
                break;
            case MENU_SET_HOME:
                setHome();
                break;
            case MENU_RESET_HOME:
                resetHome();
                break;
            default:
                break;
        }
    }

    private void toggleAdOverlay() {
        adOverlayEnabled = !adOverlayEnabled;
        if (adOverlayEnabled) {
            injectAdOverlay(webView);
            Toast.makeText(this, R.string.tip_ad_overlay_on, Toast.LENGTH_SHORT).show();
        } else {
            clearAdOverlay(webView);
            Toast.makeText(this, R.string.tip_ad_overlay_off, Toast.LENGTH_SHORT).show();
        }
    }

    private void toggleBookmark() {
        String url = webView.getUrl();
        if (url == null) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        if (bookmarkManager.contains(url)) {
            bookmarkManager.remove(url);
            Toast.makeText(this, R.string.tip_bookmark_removed, Toast.LENGTH_SHORT).show();
        } else {
            bookmarkManager.add(url, webView.getTitle());
            Toast.makeText(this, R.string.tip_bookmark_added, Toast.LENGTH_SHORT).show();
        }
    }

    private void showLinkMenu(final String url) {
        final boolean hls = MediaSniffer.isHlsUrl(url);
        final String[] actions = {
            getString(R.string.menu_open_link),
            getString(R.string.menu_open_link_new_tab),
            getString(R.string.action_copy_link),
            getString(R.string.menu_share_link),
            hls ? getString(R.string.media_hls_download) : getString(R.string.menu_download_link),
            getString(R.string.menu_bookmark_link)
        };
        new AlertDialog.Builder(this)
            .setTitle(url)
            .setItems(actions, (dialog, which) -> {
                if (which == 0) {
                    webView.loadUrl(url);
                } else if (which == 1) {
                    newTab(url);
                } else if (which == 2) {
                    copyToClipboard(url, R.string.tip_link_copied);
                } else if (which == 3) {
                    shareText(url);
                } else if (which == 4) {
                    if (hls) {
                        startHlsDownload(url, webView.getUrl());
                    } else {
                        startDownload(url, null, null, null);
                    }
                } else {
                    bookmarkManager.add(url, url);
                    Toast.makeText(MainActivity.this, R.string.tip_bookmark_added, Toast.LENGTH_SHORT).show();
                }
            })
            .show();
    }

    private void showImageMenu(final String imageUrl) {
        final String[] actions = {
            getString(R.string.menu_view_image),
            getString(R.string.menu_copy_image),
            getString(R.string.menu_share_image),
            getString(R.string.menu_download_image)
        };
        new AlertDialog.Builder(this)
            .setTitle(imageUrl)
            .setItems(actions, (dialog, which) -> {
                if (which == 0) {
                    webView.loadUrl(imageUrl);
                } else if (which == 1) {
                    copyToClipboard(imageUrl, R.string.tip_image_copied);
                } else if (which == 2) {
                    shareText(imageUrl);
                } else {
                    startDownload(imageUrl, null, null, null);
                }
            })
            .show();
    }

    private void copyToClipboard(String text, int toastRes) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        cm.setPrimaryClip(ClipData.newPlainText("dibao", text));
        Toast.makeText(this, toastRes, Toast.LENGTH_SHORT).show();
    }
    private void startDownload(final String url, final String userAgent, final String contentDisposition, final String mimetype) {
        downloadOrMerge(url, userAgent, contentDisposition, mimetype);
    }

    /** 交给自研多线程下载服务；HLS 已在 downloadOrMerge 里分流走了。 */
    private void doDownload(String url, String userAgent, String contentDisposition, String mimetype) {
        try {
            String fileName = URLUtil.guessFileName(url, contentDisposition, mimetype);
            requestNotificationPermissionIfNeeded();
            Intent intent = new Intent(this, DownloadService.class);
            intent.setAction(DownloadService.ACTION_START);
            intent.putExtra(DownloadService.EXTRA_URL, url);
            intent.putExtra(DownloadService.EXTRA_NAME, fileName);
            intent.putExtra(DownloadService.EXTRA_MIME, mimetype);
            intent.putExtra(DownloadService.EXTRA_USER_AGENT, userAgent);
            intent.putExtra(DownloadService.EXTRA_REFERER, webView == null ? null : webView.getUrl());
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            Toast.makeText(this, R.string.tip_start_download, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            LogUtil.log("下载失败", e);
            Toast.makeText(this, "下载失败: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    /** Android 13+ 通知栏权限，拒绝也不影响下载，只是看不到进度通知。 */
    private void requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return;
        requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, REQ_NOTIF_PERM);
    }

    /** .m3u8 走分片下载合并，其余交给系统下载管理器 */
    private void downloadOrMerge(String url, String userAgent, String contentDisposition, String mimetype) {
        if (MediaSniffer.isHlsUrl(url)) {
            startHlsDownload(url, webView == null ? null : webView.getUrl());
            return;
        }
        doDownload(url, userAgent, contentDisposition, mimetype);
    }

    private interface MediaScanCallback {
        void onResult(List<String> domUrls);
    }

    private void showMediaExtract() {
        if (webView == null || webView.getUrl() == null || isInternalUrl(webView.getUrl())) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, R.string.media_scanning, Toast.LENGTH_SHORT).show();
        final MediaSniffer sniffer = sniffers.get(webView);
        injectMediaScan(webView, domUrls -> showMediaListDialog(domUrls, sniffer));
    }

    /** 扫 DOM 里的 video/source/audio 以及指向媒体文件的链接，回传一个 URL 列表 */
    private void injectMediaScan(WebView target, final MediaScanCallback callback) {
        String js = "(function(){"
            + "var out=[];"
            + "function push(u){if(!u){return;}if(u.indexOf('blob:')===0||u.indexOf('data:')===0){return;}if(out.indexOf(u)<0){out.push(u);}}"
            + "function take(list){for(var i=0;i<list.length;i++){push(list[i].currentSrc);push(list[i].src);"
            + "var sources=list[i].getElementsByTagName('source');"
            + "for(var j=0;j<sources.length;j++){push(sources[j].src);}}}"
            + "take(document.getElementsByTagName('video'));"
            + "take(document.getElementsByTagName('audio'));"
            + "var links=document.getElementsByTagName('a');"
            + "var re=/\\.(mp4|webm|m4v|mov|mkv|flv|3gp|mp3|m4a|aac|ogg|oga|flac|wav|opus|m3u8)([?#]|$)/i;"
            + "for(var n=0;n<links.length&&out.length<60;n++){var h=links[n].href;if(h&&re.test(h)){push(h);}}"
            + "return out.join('\\n');"
            + "})()";
        target.evaluateJavascript(js, new android.webkit.ValueCallback<>() {
                @Override
                public void onReceiveValue(String value) {
                    List<String> urls = new ArrayList<>();
                    if (value != null && value.length() > 2) {
                        String body = value.substring(1, value.length() - 1)
                            .replace("\\n", "\n")
                            .replace("\\/", "/")
                            .replace("\\\"", "\"")
                            .replace("\\\\", "\\");
                        String[] lines = body.split("\n");
                        for (int i = 0; i < lines.length; i++) {
                            String url = lines[i].trim();
                            if (!url.isEmpty()) urls.add(url);
                        }
                    }
                    callback.onResult(urls);
                }
            });
    }

    private void showMediaListDialog(List<String> domUrls, MediaSniffer sniffer) {
        final List<MediaSniffer.MediaItem> items = new ArrayList<>();
        if (sniffer != null) {
            items.addAll(sniffer.list());
        }
        for (int i = 0; i < domUrls.size(); i++) {
            MediaSniffer.MediaItem found = MediaSniffer.classifyElement(domUrls.get(i));
            if (found == null) continue;
            boolean duplicate = false;
            for (int j = 0; j < items.size(); j++) {
                if (items.get(j).url.equals(found.url)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) items.add(found);
        }
        if (items.isEmpty()) {
            Toast.makeText(this, R.string.media_empty, Toast.LENGTH_LONG).show();
            return;
        }
        if (items.size() > 50) {
            items.subList(50, items.size()).clear();
        }
        String[] labels = new String[items.size()];
        for (int i = 0; i < items.size(); i++) {
            labels[i] = mediaKindLabel(items.get(i)) + " " + shortUrl(items.get(i).url);
        }
        new AlertDialog.Builder(this)
            .setTitle(R.string.media_title)
            .setItems(labels, (dialog, which) -> showMediaItemActions(items.get(which)))
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }

    private void showMediaItemActions(final MediaSniffer.MediaItem item) {
        final boolean hls = "hls".equals(item.kind);
        final String[] actions = hls
            ? new String[] { getString(R.string.media_hls_download), getString(R.string.media_copy) }
            : new String[] { getString(R.string.media_download), getString(R.string.media_copy) };
        new AlertDialog.Builder(this)
            .setTitle(item.url)
            .setItems(actions, (dialog, which) -> {
                if (which == 0) {
                    if (hls) {
                        startHlsDownload(item.url, webView == null ? null : webView.getUrl());
                    } else {
                        startDownload(item.url, null, null, null);
                    }
                } else {
                    copyToClipboard(item.url, R.string.tip_media_copied);
                }
            })
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }

    private String mediaKindLabel(MediaSniffer.MediaItem item) {
        if ("hls".equals(item.kind)) return getString(R.string.media_kind_hls);
        if ("audio".equals(item.kind)) return getString(R.string.media_kind_audio);
        return getString(R.string.media_kind_video);
    }

    private String shortUrl(String url) {
        if (url == null) return "";
        String text = url;
        int query = text.indexOf('?');
        if (query > 0) text = text.substring(0, query) + "?…";
        if (text.length() > 64) {
            text = text.substring(0, 36) + "…" + text.substring(text.length() - 24);
        }
        return text;
    }

    private void startHlsDownload(final String url, final String pageUrl) {
        if (url == null || !url.toLowerCase(Locale.ROOT).startsWith("http")) {
            Toast.makeText(this, R.string.tip_media_need_http, Toast.LENGTH_SHORT).show();
            return;
        }
        String userAgent = webView == null ? null : webView.getSettings().getUserAgentString();
        String fileName = buildHlsFileName();
        requestNotificationPermissionIfNeeded();
        Intent intent = new Intent(this, DownloadService.class);
        intent.setAction(DownloadService.ACTION_START_HLS);
        intent.putExtra(DownloadService.EXTRA_URL, url);
        intent.putExtra(DownloadService.EXTRA_NAME, fileName);
        intent.putExtra(DownloadService.EXTRA_REFERER, pageUrl);
        intent.putExtra(DownloadService.EXTRA_USER_AGENT, userAgent);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
        Toast.makeText(this, R.string.tip_start_download, Toast.LENGTH_SHORT).show();
    }

    private String buildHlsFileName() {
        String title = webView == null ? null : webView.getTitle();
        String name = TextUtils.isEmpty(title) ? "dibao_video" : title;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_') sb.append(c);
            else sb.append('_');
        }
        String cleaned = sb.toString();
        if (cleaned.isEmpty()) cleaned = "dibao_video";
        if (cleaned.length() > 40) cleaned = cleaned.substring(0, 40);
        return cleaned + ".ts";
    }

    private void toggleElementBlock() {
        if (!elementBlockPicking && webView.getUrl() == null) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        elementBlockPicking = !elementBlockPicking;
        if (elementBlockPicking) {
            injectElementPicker(webView);
            Toast.makeText(this, R.string.tip_block_on, Toast.LENGTH_LONG).show();
        } else {
            removeElementPicker(webView);
            Toast.makeText(this, R.string.tip_block_off, Toast.LENGTH_SHORT).show();
        }
    }

    private void clearSiteBlock() {
        String host = currentHost();
        if (host == null) return;
        if (elementBlockManager.getRules(host).isEmpty()) {
            Toast.makeText(this, R.string.tip_block_none, Toast.LENGTH_SHORT).show();
            return;
        }
        elementBlockManager.clearHost(host);
        injectBlockCss(webView);
        Toast.makeText(this, R.string.tip_block_cleared, Toast.LENGTH_SHORT).show();
    }

    private void toggleIncognito() {
        incognito = !incognito;
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(!incognito);
        for (WebView tab : tabs) {
            cookieManager.setAcceptThirdPartyCookies(tab, !incognito);
            tab.getSettings().setCacheMode(incognito ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);
        }
        if (incognito) {
            if (webView != null) webView.clearCache(true);
        } else {
            WebStorage.getInstance().deleteAllData();
            if (webView != null) {
                webView.clearCache(true);
                webView.clearFormData();
            }
        }
        Toast.makeText(this, incognito ? R.string.tip_incognito_on : R.string.tip_incognito_off, Toast.LENGTH_SHORT).show();
    }

    private String currentHost() {
        return hostOf(webView);
    }

    private static String hostOf(String url) {
        if (url == null) return null;
        try {
            String host = Uri.parse(url).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return null;
        }
    }

    private String hostOf(WebView view) {
        if (view == null || view.getUrl() == null) return null;
        return Uri.parse(view.getUrl()).getHost();
    }

    private void injectBlockCss(WebView target) {
        String host = hostOf(target);
        String css = host == null ? "" : elementBlockManager.buildCss(host);
        String js = "(function(){"
            + "var old=document.getElementById('dibao-block-style');"
            + "if(old&&old.parentNode){old.parentNode.removeChild(old);}"
            + "var css=" + org.json.JSONObject.quote(css) + ";"
            + "if(!css){return;}"
            + "var style=document.createElement('style');"
            + "style.id='dibao-block-style';"
            + "style.textContent=css;"
            + "(document.head||document.documentElement).appendChild(style);"
            + "})()";
        target.evaluateJavascript(js, null);
    }

    private void injectElementPicker(WebView target) {
        String js = "(function(){"
            + "if(window.dibaoPicker){return;}"
            + "window.dibaoSelector=function(el){"
            + "if(!el||el===document.body){return 'body';}"
            + "var path=[];"
            + "while(el&&el.nodeType===1&&el!==document.body){"
            + "var sel=el.tagName.toLowerCase();"
            + "if(el.id){path.unshift('#'+el.id);break;}"
            + "var parent=el.parentNode;"
            + "if(parent){var idx=1,sib=el;while((sib=sib.previousElementSibling)){idx++;}sel=sel+':nth-child('+idx+')';}"
            + "path.unshift(sel);el=el.parentNode;}"
            + "return path.join(' > ');"
            + "};"
            + "window.dibaoPicker=function(e){"
            + "e.preventDefault();e.stopPropagation();"
            + "if(e.target){DiBaoBridge.onElementPicked(window.dibaoSelector(e.target));}"
            + "};"
            + "document.addEventListener('click',window.dibaoPicker,true);"
            + "})()";
        target.evaluateJavascript(js, null);
    }

    private void removeElementPicker(WebView target) {
        String js = "(function(){"
            + "if(window.dibaoPicker){"
            + "document.removeEventListener('click',window.dibaoPicker,true);"
            + "window.dibaoPicker=null;"
            + "}"
            + "})()";
        target.evaluateJavascript(js, null);
    }

    private class WebBridge {
        private final WebView target;
        /** 由 WebViewClient 的页面回调维护；不依赖 getUrl()，避免 file:// 页取不到值 */
        private volatile boolean internalPage = true;

        WebBridge(WebView target) {
            this.target = target;
        }

        private boolean blocked() {
            return !internalPage;
        }

        @JavascriptInterface
        public void onElementPicked(final String selector) {
            if (!elementBlockPicking) return;
            runOnUiThread(() -> {
                String host = hostOf(target);
                if (host == null || selector == null || selector.isEmpty()) return;
                elementBlockManager.addRule(host, selector);
                injectBlockCss(target);
                Toast.makeText(MainActivity.this, R.string.tip_block_added, Toast.LENGTH_SHORT).show();
            });
        }

        @JavascriptInterface
        public void adRects(final String data) {
            if (!adOverlayEnabled || target != webView) return;
            runOnUiThread(() -> renderAdOverlays(data));
        }

        /** 3D 预览页分块拉取模型字节；只能读到当前正在预览的那一个文件 */
        /** 供起始页渲染书签与最近浏览，返回 {"bookmarks":[…],"history":[…]} */
        @JavascriptInterface
        public String getHomeData() {
            if (blocked()) return "{}";
            org.json.JSONObject root = new org.json.JSONObject();
            try {
                org.json.JSONArray bookmarks = new org.json.JSONArray();
                List<Bookmark> all = bookmarkManager.getAll();
                for (int i = 0; i < all.size() && i < MAX_HOME_BOOKMARKS; i++) {
                    Bookmark bookmark = all.get(i);
                    org.json.JSONObject item = new org.json.JSONObject();
                    item.put("title", bookmark.getTitle() == null ? "" : bookmark.getTitle());
                    item.put("url", bookmark.getUrl() == null ? "" : bookmark.getUrl());
                    bookmarks.put(item);
                }
                root.put("bookmarks", bookmarks);

                org.json.JSONArray history = new org.json.JSONArray();
                try (Cursor cursor = historyDbHelper.getAllHistory()) {
                    while (cursor.moveToNext() && history.length() < MAX_HOME_HISTORY) {
                        String title = cursor.getString(cursor.getColumnIndex("title"));
                        String url = cursor.getString(cursor.getColumnIndex("url"));
                        org.json.JSONObject item = new org.json.JSONObject();
                        item.put("title", title == null ? "" : title);
                        item.put("url", url == null ? "" : url);
                        history.put(item);
                    }
                }
                root.put("history", history);
            } catch (Exception e) {
                LogUtil.log("组装首页数据失败", e);
            }
            return root.toString();
        }

        @JavascriptInterface
        public void openUrl(final String url) {
            if (TextUtils.isEmpty(url) || blocked()) return;
            runOnUiThread(() -> handleNavigation(target, url));
        }

        @JavascriptInterface
        public void search(final String query) {
            if (TextUtils.isEmpty(query) || blocked()) return;
            runOnUiThread(() -> handleNavigation(target, searchEngineManager.buildSearchUrl(query)));
        }

    }

    private void injectAdOverlay(WebView target) {
        String jsCode = "javascript:(function() {" +
            "  if (window.dibaoInterval) { clearInterval(window.dibaoInterval); }" +
            "  var styleCache = new WeakMap();" +
            "  function styleOf(el) { var c = styleCache.get(el); if (!c) { c = window.getComputedStyle(el); styleCache.set(el, c); } return c; }" +
            "  function isTrigger(el, style, rect) {" +
            "    var tag = el.tagName.toLowerCase();" +
            "    if (tag === 'a' || tag === 'button' || tag === 'input' || tag === 'select' || tag === 'textarea' || tag === 'label' || tag === 'summary' || tag === 'area' || tag === 'iframe' || tag === 'ins') return true;" +
            "    if (el.hasAttribute('onclick') || el.hasAttribute('tabindex')) return true;" +
            "    var role = el.getAttribute('role');" +
            "    if (role === 'button' || role === 'link' || role === 'tab') return true;" +
            "    if (style.cursor === 'pointer') return true;" +
            "    if (style.position === 'fixed' || style.position === 'sticky') {" +
            "      var vw = window.innerWidth || document.documentElement.clientWidth || 1;" +
            "      var vh = window.innerHeight || document.documentElement.clientHeight || 1;" +
            "      if (rect.width >= vw * 0.4 || rect.height >= vh * 0.12 || rect.width * rect.height >= vw * vh * 0.03) return true;" +
            "    }" +
            "    return false;" +
            "  }" +
            "  function collect() {" +
            "    styleCache = new WeakMap();" +
            "    var vw = window.innerWidth || document.documentElement.clientWidth || 1;" +
            "    var vh = window.innerHeight || document.documentElement.clientHeight || 1;" +
            "    var out = [];" +
            "    var all = document.getElementsByTagName('*');" +
            "    for (var i = 0; i < all.length; i++) {" +
            "      var el = all[i];" +
            "      var rect = el.getBoundingClientRect();" +
            "      if (rect.width === 0 || rect.height === 0) continue;" +
            "      if (rect.bottom <= 0 || rect.top >= vh || rect.right <= 0 || rect.left >= vw) continue;" +
            "      var style = styleOf(el);" +
            "      if (style.visibility === 'hidden' || style.display === 'none' || style.opacity === '0') continue;" +
            "      if (!isTrigger(el, style, rect)) continue;" +
            "      out.push(Math.round(rect.left) + ',' + Math.round(rect.top) + ',' + Math.round(rect.width) + ',' + Math.round(rect.height));" +
            "    }" +
            "    var payload = Math.round(vw) + ';' + out.join(';');" +
            "    if (window.DiBaoBridge && window.DiBaoBridge.adRects) { window.DiBaoBridge.adRects(payload); }" +
            "  }" +
            "  var pending = false;" +
            "  window.dibaoScroll = function() { if (pending) return; pending = true; setTimeout(function() { pending = false; collect(); }, 200); };" +
            "  window.addEventListener('scroll', window.dibaoScroll, true);" +
            "  collect();" +
            "  window.dibaoInterval = setInterval(collect, 3000);" +
            "})()";
        target.evaluateJavascript(jsCode, null);
    }

    private void clearAdOverlay(WebView target) {
        String jsCode = "javascript:(function() {" +
            "  if (window.dibaoInterval) { clearInterval(window.dibaoInterval); window.dibaoInterval = null; }" +
            "  if (window.dibaoScroll) { window.removeEventListener('scroll', window.dibaoScroll, true); window.dibaoScroll = null; }" +
            "  if (window.DiBaoBridge && window.DiBaoBridge.adRects) { window.DiBaoBridge.adRects(''); }" +
            "})()";
        target.evaluateJavascript(jsCode, null);
        if (target == webView) {
            clearAdOverlayViews();
        }
    }

    private void clearAdOverlayViews() {
        if (adOverlayLayer != null) {
            adOverlayLayer.removeAllViews();
        }
    }

    // 将检测到的触发区坐标（CSS px，视口坐标系）换算为像素并画在 WebView 之上，可覆盖跨域 iframe 广告
    private void renderAdOverlays(String data) {
        if (adOverlayLayer == null || webView == null) return;
        adOverlayLayer.removeAllViews();
        if (data == null) return;
        String[] parts = data.split(";");
        if (parts.length < 2) return;
        float innerWidth;
        try {
            innerWidth = Float.parseFloat(parts[0]);
        } catch (NumberFormatException e) {
            return;
        }
        int viewWidth = webView.getWidth();
        if (innerWidth <= 0 || viewWidth <= 0) return;
        float scale = viewWidth / innerWidth;

        int[] wvLoc = new int[2];
        int[] layerLoc = new int[2];
        webView.getLocationInWindow(wvLoc);
        adOverlayLayer.getLocationInWindow(layerLoc);
        float dx = wvLoc[0] - layerLoc[0];
        float dy = wvLoc[1] - layerLoc[1];

        for (int i = 1; i < parts.length; i++) {
            String[] f = parts[i].split(",");
            if (f.length < 4) continue;
            try {
                int w = Math.round(Float.parseFloat(f[2]) * scale);
                int h = Math.round(Float.parseFloat(f[3]) * scale);
                if (w <= 0 || h <= 0) continue;
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
                lp.leftMargin = Math.round(dx + Float.parseFloat(f[0]) * scale);
                lp.topMargin = Math.round(dy + Float.parseFloat(f[1]) * scale);
                View box = new View(this);
                box.setBackgroundResource(R.drawable.bg_ad_overlay);
                adOverlayLayer.addView(box, lp);
            } catch (NumberFormatException e) {
                continue;
            }
        }
    }

    /** 连通测试失败时，顺带查一下该域名 IP 的归属国 */
    private String describeIpOf(String url) {
        try {
            String host = new URL(url).getHost();
            if (host == null) return "";
            String ip = InetAddress.getByName(host).getHostAddress();
            if (ip == null) return "";
            if (ip.contains(":")) return getString(R.string.error_ip_v6, ip);
            IpGeoDb db = IpGeoDb.getInstance(this);
            String code = db.lookup(ip);
            if (code == null || "ZZ".equals(code)) return getString(R.string.error_ip_unknown, ip);
            return getString(R.string.error_ip_country, ip, db.countryName(code) + " (" + code + ")");
        } catch (Exception e) {
            LogUtil.log("查询 IP 归属失败", e);
            return getString(R.string.error_ip_resolve_failed);
        }
    }

    private void showUrlTestDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_url_test, null);
        final EditText etTestUrl = dialogView.findViewById(R.id.etTestUrl);
        final TextView tvResult = dialogView.findViewById(R.id.tvTestResult);

        final AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(R.string.url_test_title)
            .setView(dialogView)
            .setNegativeButton(R.string.action_cancel, null)
            .create();

        dialogView.findViewById(R.id.btnDoTest).setOnClickListener(v -> {
            String input = etTestUrl.getText().toString().trim();
            if (TextUtils.isEmpty(input)) {
                Toast.makeText(MainActivity.this, R.string.tip_test_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            if (!input.startsWith("http://") && !input.startsWith("https://")) {
                input = "https://" + input;
            }
            final String finalUrl = input;
            tvResult.setVisibility(View.VISIBLE);
            tvResult.setText(R.string.tip_testing);

            new Thread(() -> {
                HttpURLConnection connection = null;
                String resultMessage;
                boolean failed = false;
                try {
                    URL url = new URL(finalUrl);
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("HEAD");
                    connection.setConnectTimeout(4000);
                    connection.setReadTimeout(4000);
                    connection.setInstanceFollowRedirects(false);
                    int responseCode = connection.getResponseCode();
                    if (responseCode >= 200 && responseCode < 400) {
                        resultMessage = "连通成功，状态码: " + responseCode;
                    } else {
                        resultMessage = "服务器已响应，状态码: " + responseCode;
                    }
                } catch (Exception e) {
                    resultMessage = "无法连接：" + e.getMessage();
                    failed = true;
                } finally {
                    if (connection != null) connection.disconnect();
                }
                if (failed) {
                    resultMessage = resultMessage + "\n\n" + describeIpOf(finalUrl);
                }
                final String finalMessage = resultMessage;
                runOnUiThread(() -> tvResult.setText(finalMessage));
            }).start();
        });
        dialog.show();
    }

    private void startNetworkMonitoring() {
        if (isMonitoring) return;
        isMonitoring = true;
        lastRxBytes = TrafficStats.getUidRxBytes(android.os.Process.myUid());
        lastTxBytes = TrafficStats.getUidTxBytes(android.os.Process.myUid());
        lastTimeStamp = System.currentTimeMillis();
        speedTask = () -> {
            if (!isMonitoring) return;
            updateNetworkSpeed();
            uiHandler.postDelayed(speedTask, 1000);
        };
        pingTask = () -> {
            if (!isMonitoring) return;
            updateNetworkPing();
            uiHandler.postDelayed(pingTask, 3000);
        };
        uiHandler.postDelayed(speedTask, 1000);
        uiHandler.postDelayed(pingTask, 3000);
    }

    private void stopNetworkMonitoring() {
        isMonitoring = false;
        uiHandler.removeCallbacksAndMessages(null);
    }

    private void updateNetworkSpeed() {
        long currentRxBytes = TrafficStats.getUidRxBytes(android.os.Process.myUid());
        long currentTxBytes = TrafficStats.getUidTxBytes(android.os.Process.myUid());
        long currentTimeStamp = System.currentTimeMillis();
        if (currentRxBytes == -1 || currentTxBytes == -1) {
            updateMonitorText(currentPing, null);
            return;
        }
        long timeDiff = currentTimeStamp - lastTimeStamp;
        if (timeDiff <= 0) return;
        long totalDiff = (currentRxBytes - lastRxBytes) + (currentTxBytes - lastTxBytes);
        long speedKB = (totalDiff / timeDiff) * 1000 / 1024;
        lastRxBytes = currentRxBytes;
        lastTxBytes = currentTxBytes;
        lastTimeStamp = currentTimeStamp;
        updateMonitorText(currentPing, speedKB);
    }

    private void updateNetworkPing() {
        new Thread(() -> {
            int pingResult = -1;
            try {
                Process process = Runtime.getRuntime().exec("ping -c 1 -W 2 223.5.5.5");
                BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("time=")) {
                        int startIndex = line.indexOf("time=") + 5;
                        int endIndex = line.indexOf(" ms", startIndex);
                        if (endIndex > startIndex) {
                            pingResult = (int) Float.parseFloat(line.substring(startIndex, endIndex).trim());
                            break;
                        }
                    }
                }
                reader.close();
                process.destroy();
            } catch (Exception e) { pingResult = -1; }
            final int finalPing = pingResult;
            uiHandler.post(() -> {
                currentPing = finalPing;
                updateMonitorText(currentPing, null);
            });
        }).start();
    }

    private void updateMonitorText(int ping, Long speedKB) {
        StringBuilder sb = new StringBuilder();
        sb.append(ping >= 0 ? "Ping: " + ping + " ms" : "Ping: 超时").append("\n");
        if (speedKB != null) {
            if (speedKB >= 1024) sb.append("网速: ").append(String.format("%.1f MB/s", speedKB / 1024.0));
            else sb.append("网速: ").append(speedKB).append(" KB/s");
        } else sb.append("网速: --");
        networkMonitor.setText(sb.toString());
    }

    private static String jsString(String text) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\' || c == '"') sb.append('\\');
            sb.append(c);
        }
        return sb.append('"').toString();
    }

    private void goHome() {
        if (webView == null) return;
        String target = homeUrl();
        if (target.equals(webView.getUrl())) return;
        webView.loadUrl(target);
    }

    /** 首页与空白页属于浏览器内部页面，不该出现在地址栏和浏览历史里 */
    private boolean isInternalUrl(String url) {
        return url != null && (url.startsWith("file:///android_asset/") || url.equals("about:blank"));
    }
    /** 所有主框架导航的统一入口 */
    private boolean handleNavigation(WebView view, String url) {
        if (url == null) return true;
        view.loadUrl(url);
        return true;
    }

    private void showSitePermissionDialog() {
        final String host = currentHost();
        if (host == null) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_site_permission, null);
        TextView tvHost = dialogView.findViewById(R.id.tvPermHost);
        TextView tvSecure = dialogView.findViewById(R.id.tvPermSecure);
        Switch swGeo = dialogView.findViewById(R.id.swGeo);
        Switch swCam = dialogView.findViewById(R.id.swCam);
        Switch swMic = dialogView.findViewById(R.id.swMic);

        tvHost.setText(host);
        String url = webView == null ? null : webView.getUrl();
        boolean secure = url != null && url.startsWith("https://");
        tvSecure.setText(secure ? R.string.site_perm_secure_yes : R.string.site_perm_secure_no);
        tvSecure.setTextColor(secure
                              ? getResources().getColor(R.color.text_secondary)
                              : android.graphics.Color.parseColor("#D93025"));

        bindPermissionSwitch(swGeo, host, SitePermissionManager.PERM_GEO, R.string.site_perm_geo);
        bindPermissionSwitch(swCam, host, SitePermissionManager.PERM_CAM, R.string.site_perm_cam);
        bindPermissionSwitch(swMic, host, SitePermissionManager.PERM_MIC, R.string.site_perm_mic);

        new AlertDialog.Builder(this)
            .setTitle(R.string.action_site_permission)
            .setView(dialogView)
            .setNegativeButton(R.string.action_close, null)
            .show();
    }

    /** 先把开关拨到已保存的状态，再挂监听，避免初始化时误触发写入 */
    private void bindPermissionSwitch(Switch sw, final String host, final String permission, final int labelRes) {
        sw.setChecked(sitePermissionManager.isAllowed(host, permission));
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                ensureAppPermissionThenAllow(host, permission, buttonView, labelRes);
            } else {
                sitePermissionManager.setAllowed(host, permission, false);
                Toast.makeText(MainActivity.this,
                               getString(R.string.tip_perm_off, getString(labelRes)),
                               Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void ensureAppPermissionThenAllow(String host, String permission, CompoundButton sw, int labelRes) {
        String[] systemPerms = systemPermissionsFor(permission);
        if (systemPerms != null && !hasSystemPermissions(systemPerms)) {
            pendingPermHost = host;
            pendingPermName = permission;
            pendingPermSwitch = sw;
            requestPermissions(systemPerms, REQ_SITE_PERM);
            return;
        }
        sitePermissionManager.setAllowed(host, permission, true);
        Toast.makeText(this, getString(R.string.tip_perm_on, getString(labelRes)), Toast.LENGTH_SHORT).show();
    }

    private String[] systemPermissionsFor(String permission) {
        if (SitePermissionManager.PERM_CAM.equals(permission)) return new String[] { Manifest.permission.CAMERA };
        if (SitePermissionManager.PERM_MIC.equals(permission)) return new String[] { Manifest.permission.RECORD_AUDIO };
        if (SitePermissionManager.PERM_GEO.equals(permission)) return new String[] { Manifest.permission.ACCESS_FINE_LOCATION };
        return null;
    }

    private int permissionLabelRes(String permission) {
        if (SitePermissionManager.PERM_CAM.equals(permission)) return R.string.site_perm_cam;
        if (SitePermissionManager.PERM_MIC.equals(permission)) return R.string.site_perm_mic;
        return R.string.site_perm_geo;
    }

    private boolean hasSystemPermissions(String[] perms) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) return true;
        for (int i = 0; i < perms.length; i++) {
            if (checkSelfPermission(perms[i]) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        // 通知权限被拒时下载照常进行，只是看不到进度通知，无需处理
        if (requestCode == REQ_NOTIF_PERM) return;
        if (requestCode != REQ_SITE_PERM) return;
        boolean granted = grantResults.length > 0;
        for (int i = 0; i < grantResults.length; i++) {
            if (grantResults[i] != PackageManager.PERMISSION_GRANTED) granted = false;
        }
        String host = pendingPermHost;
        String permission = pendingPermName;
        CompoundButton sw = pendingPermSwitch;
        pendingPermHost = null;
        pendingPermName = null;
        pendingPermSwitch = null;
        if (host == null || permission == null) return;
        if (granted) {
            sitePermissionManager.setAllowed(host, permission, true);
        } else {
            if (sw != null) sw.setChecked(false);
            Toast.makeText(this, getString(R.string.tip_perm_sys_denied, getString(permissionLabelRes(permission))),
                           Toast.LENGTH_SHORT).show();
        }
    }

    /** “默认拒绝”：同一个网站只提醒一次，之后静默拒绝，不再打扰 */
    private void noteDeniedOnce(String host, String label) {
        if (host == null || sitePermissionManager.isPrompted(host)) return;
        sitePermissionManager.markPrompted(host);
        Toast.makeText(this, getString(R.string.tip_perm_denied_once, label), Toast.LENGTH_LONG).show();
    }

    private void loadUrlFromInput() {
        String input = urlInput.getText().toString().trim();
        if (TextUtils.isEmpty(input)) {
            Toast.makeText(this, R.string.tip_empty_url, Toast.LENGTH_SHORT).show();
            return;
        }
        hideKeyboard();
        handleNavigation(webView, normalizeUrl(input));
    }

    /** 有 scheme 的按原样打开，像网址的补 https://，其余交给默认搜索引擎 */
    private String normalizeUrl(String input) {
        if (input.contains("://") || input.startsWith("about:") || input.startsWith("javascript:")) {
            return input;
        }
        if (isLikelyUrl(input)) {
            return "https://" + input;
        }
        return searchEngineManager.buildSearchUrl(input);
    }

    private boolean isLikelyUrl(String input) {
        if (input.contains(" ")) return false;
        int dot = input.indexOf('.');
        return dot > 0 && dot < input.length() - 1;
    }

    private void updateNavButtons() {
        if (webView == null) return;
        boolean canBack = webView.canGoBack();
        boolean canForward = webView.canGoForward();
        btnBack.setEnabled(canBack);
        btnForward.setEnabled(canForward);
        btnBack.setAlpha(canBack ? 1f : 0.4f);
        btnForward.setAlpha(canForward ? 1f : 0.4f);
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        btnRefresh.setImageResource(loading ? R.drawable.ic_close : R.drawable.ic_refresh);
        btnRefresh.setContentDescription(getString(loading ? R.string.nav_stop : R.string.nav_refresh));
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
        urlInput.clearFocus();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            handleBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /** 还能后退就后退；页面卡住退不出去时给强制退出；已到最底层则“再按一次退出应用” */
    private void handleBack() {
        if (webView != null && webView.canGoBack()) {
            String url = webView.getUrl();
            long now = System.currentTimeMillis();
            if (url != null && url.equals(lastBackUrl) && now - lastBackPressTime < STUCK_INTERVAL) {
                backStuckCount++;
            } else {
                backStuckCount = 1;
            }
            lastBackUrl = url;
            lastBackPressTime = now;

            webView.goBack();
            if (backStuckCount >= 3) {
                backStuckCount = 0;
                showForceExitDialog();
            }
            return;
        }

        long now = System.currentTimeMillis();
        if (now - lastBackTime < EXIT_INTERVAL) {
            finish();
        } else {
            lastBackTime = now;
            Toast.makeText(this, R.string.tip_exit_again, Toast.LENGTH_SHORT).show();
        }
    }

    private void showForceExitDialog() {
        new AlertDialog.Builder(this)
            .setTitle(R.string.force_exit_page_title)
            .setMessage(R.string.force_exit_page_message)
            .setPositiveButton(R.string.action_force_exit, (dialog, which) -> {
                if (webView != null) {
                    webView.loadUrl("about:blank");
                }
            })
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }

    @Override
    protected void onDestroy() {
        LogUtil.log("MainActivity onDestroy");
        saveSession();
        stopNetworkMonitoring();
        for (WebView tab : tabs) {
            tab.stopLoading();
            tab.loadUrl("about:blank");
            tab.removeAllViews();
            tab.destroy();
        }
        tabs.clear();
        webView = null;
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_FILE_CHOOSER) return;
        if (filePathCallback == null) return;
        Uri[] results = null;
        if (resultCode == RESULT_OK && data != null) {
            if (data.getClipData() != null) {
                ClipData clip = data.getClipData();
                int count = clip.getItemCount();
                results = new Uri[count];
                for (int i = 0; i < count; i++) {
                    results[i] = clip.getItemAt(i).getUri();
                }
            } else if (data.getData() != null) {
                results = new Uri[] { data.getData() };
            }
        }
        filePathCallback.onReceiveValue(results);
        filePathCallback = null;
    }

    /** accept 里可能是 mime（image/*）或扩展名（.png），统一成 mime 交给选择器 */
    private String mimeFromAccept(String accept) {
        if (TextUtils.isEmpty(accept)) return "*/*";
        if (accept.startsWith(".")) {
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(accept.substring(1).toLowerCase(Locale.ROOT));
            return TextUtils.isEmpty(mime) ? "*/*" : mime;
        }
        return accept;
    }

    /** 系统默认 UA 去掉 "; wv" 标记，避免被风控当成 WebView 加重挑战 */
    private String baseUserAgent() {
        if (defaultUa == null) {
            String ua = WebSettings.getDefaultUserAgent(this);
            defaultUa = ua == null ? null : ua.replace("; wv", "").replace(" wv", "");
        }
        return defaultUa;
    }

    private void toggleDesktopMode() {
        desktopMode = !desktopMode;
        persistPrefs();
        for (WebView tab : tabs) {
            tab.getSettings().setUserAgentString(desktopMode ? DESKTOP_UA : baseUserAgent());
            tab.reload();
        }
        Toast.makeText(this, desktopMode ? R.string.tip_desktop_on : R.string.tip_desktop_off, Toast.LENGTH_SHORT).show();
    }
    private void persistPrefs() {
        prefs.edit().putBoolean(PREF_DESKTOP, desktopMode).apply();
    }

    private void showFindDialog() {
        if (webView == null || webView.getUrl() == null || isInternalUrl(webView.getUrl())) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_find, null);
        final EditText etFind = dialogView.findViewById(R.id.etFind);
        final TextView tvCount = dialogView.findViewById(R.id.tvFindCount);
        final WebView target = webView;

        final AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(R.string.action_find)
            .setView(dialogView)
            .setNegativeButton(R.string.action_close, null)
            .create();

        target.setFindListener((activeMatchOrdinal, numberOfMatches, isDoneCounting) -> {
            if (numberOfMatches == 0) {
                tvCount.setText(R.string.find_no_result);
            } else {
                tvCount.setText(getString(R.string.find_count, activeMatchOrdinal, numberOfMatches));
            }
        });

        etFind.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    String text = s.toString();
                    if (text.isEmpty()) {
                        target.clearMatches();
                        tvCount.setText("");
                    } else {
                        target.findAllAsync(text);
                    }
                }
            });

        dialogView.findViewById(R.id.btnFindPrev).setOnClickListener(v -> target.findNext(false));
        dialogView.findViewById(R.id.btnFindNext).setOnClickListener(v -> target.findNext(true));

        dialog.setOnDismissListener(d -> target.clearMatches());
        dialog.show();
    }

    private void handlePageError(final WebView view, String url, final boolean timeout) {
        if (url == null || isInternalUrl(url)) return;
        long now = System.currentTimeMillis();
        if (url.equals(lastErrorUrl) && now - lastErrorTime < 5000) return;
        lastErrorUrl = url;
        lastErrorTime = now;

        final String host = Uri.parse(url).getHost();
        if (host == null) return;
        new Thread(() -> {
            String ip = null;
            String country = null;
            try {
                InetAddress address = InetAddress.getByName(host);
                ip = address.getHostAddress();
                if (ip != null && !ip.contains(":")) {
                    IpGeoDb db = IpGeoDb.getInstance(MainActivity.this);
                    String code = db.lookup(ip);
                    if (code != null && !"ZZ".equals(code)) {
                        country = db.countryName(code) + " (" + code + ")";
                    }
                }
            } catch (Exception e) {
                LogUtil.log("解析域名失败: " + host, e);
            }
            final String resolvedIp = ip;
            final String resolvedCountry = country;
            uiHandler.post(() -> showPageErrorDialog(host, resolvedIp, resolvedCountry, timeout));
        }).start();
    }

    private void showPageErrorDialog(String host, String ip, String country, boolean timeout) {
        String detail;
        if (ip == null) {
            detail = getString(R.string.error_ip_resolve_failed);
        } else if (ip.contains(":")) {
            detail = getString(R.string.error_ip_v6, ip);
        } else if (country == null) {
            detail = getString(R.string.error_ip_unknown, ip);
        } else {
            detail = getString(R.string.error_ip_country, ip, country);
        }
        String head = timeout ? getString(R.string.timeout_page_message, host)
                              : getString(R.string.error_page_message, host);
        new AlertDialog.Builder(this)
            .setTitle(timeout ? R.string.timeout_page_title : R.string.error_page_title)
            .setMessage(head + "\n\n" + detail)
            .setPositiveButton(R.string.action_close, null)
            .show();
    }

    /** 退出前把当前标签存下来（内部页、无痕不留）；供下次启动询问是否恢复 */
    private void saveSession() {
        try {
            org.json.JSONArray array = new org.json.JSONArray();
            int index = -1;
            if (!incognito) {
                for (int i = 0; i < tabs.size(); i++) {
                    String url = tabs.get(i).getUrl();
                    if (url == null || isInternalUrl(url)) continue;
                    array.put(url);
                    if (i == currentTabIndex) index = array.length() - 1;
                }
            }
            prefs.edit().putString(PREF_SESSION, array.toString())
                 .putInt(PREF_SESSION_INDEX, index).apply();
        } catch (Exception e) {
            LogUtil.log("保存会话失败", e);
        }
    }

    /** 冷启动时若上次有网页，问一次是否恢复（不自动恢复） */
    private void maybePromptRestore() {
        Intent intent = getIntent();
        if (intent != null && intent.hasExtra("load_url")) return;
        String json = prefs.getString(PREF_SESSION, null);
        if (json == null) return;
        final List<String> urls = new ArrayList<>();
        try {
            org.json.JSONArray array = new org.json.JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                String url = array.optString(i);
                if (url != null && !url.isEmpty()) urls.add(url);
            }
        } catch (Exception e) {
            LogUtil.log("读取会话失败", e);
        }
        if (urls.isEmpty()) {
            prefs.edit().remove(PREF_SESSION).remove(PREF_SESSION_INDEX).apply();
            return;
        }
        final int restoreIndex = prefs.getInt(PREF_SESSION_INDEX, -1);
        new AlertDialog.Builder(this)
            .setTitle(R.string.session_restore_title)
            .setMessage(getString(R.string.session_restore_message, urls.size()))
            .setPositiveButton(R.string.session_restore_apply, (dialog, which) -> restoreSession(urls, restoreIndex))
            .setNegativeButton(R.string.session_restore_skip, (dialog, which) ->
                prefs.edit().remove(PREF_SESSION).remove(PREF_SESSION_INDEX).apply())
            .show();
    }

    private void restoreSession(List<String> urls, int index) {
        clearAllTabs();
        for (int i = 0; i < urls.size(); i++) {
            newTab(urls.get(i));
        }
        if (index >= 0 && index < tabs.size()) {
            switchTab(index);
        }
    }

    /** 直接清空所有标签，不走 closeTab（其会在空时自动补首页，造成循环） */
    private void clearAllTabs() {
        for (int i = 0; i < tabs.size(); i++) {
            WebView tab = tabs.get(i);
            webViewContainer.removeView(tab);
            tab.stopLoading();
            tab.loadUrl("about:blank");
            tab.removeAllViews();
            tab.destroy();
        }
        tabs.clear();
        sniffers.clear();
        webView = null;
        currentTabIndex = -1;
    }

    private int downloadThreads() {
        int v = prefs.getInt(PREF_THREADS, 4);
        if (v < 1) v = 1;
        if (v > 16) v = 16;
        return v;
    }

    private void showDownloadSettingsDialog() {
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(downloadThreads()));
        input.setSelection(input.getText().length());
        new AlertDialog.Builder(this)
            .setTitle(R.string.download_settings_title)
            .setMessage(R.string.download_settings_message)
            .setView(input)
            .setPositiveButton(R.string.action_save, (dialog, which) -> {
                int value;
                try {
                    value = Integer.parseInt(input.getText().toString().trim());
                } catch (Exception e) {
                    value = 4;
                }
                if (value < 1) value = 1;
                if (value > 16) value = 16;
                prefs.edit().putInt(PREF_THREADS, value).apply();
                Toast.makeText(MainActivity.this, getString(R.string.download_settings_saved, value), Toast.LENGTH_SHORT).show();
            })
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }

    private void confirmClearSiteData() {
        String url = webView == null ? null : webView.getUrl();
        if (url == null || isInternalUrl(url)) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        String host = Uri.parse(url).getHost();
        new AlertDialog.Builder(this)
            .setTitle(R.string.clear_site_title)
            .setMessage(getString(R.string.clear_site_message, host == null ? url : host))
            .setPositiveButton(R.string.clear_site_ok, (dialog, which) -> clearSiteData(url))
            .setNegativeButton(R.string.action_cancel, null)
            .show();
    }

    /** 清除当前网站自己的 Cookie 与本地存储（localStorage/IndexedDB/Service Worker 等），然后刷新。 */
    private void clearSiteData(String url) {
        String host = Uri.parse(url).getHost();
        if (host == null) return;
        final List<String> hosts = variantHosts(host);

        // 1) 页面内清理：localStorage/sessionStorage/IndexedDB/CacheStorage/ServiceWorker
        if (webView != null) {
            webView.evaluateJavascript(CLEAR_PAGE_STORAGE_JS, null);
        }

        // 2) Cookie：对 host 变体 × http/https 逐个删除可见的 Cookie
        CookieManager cm = CookieManager.getInstance();
        for (String h : hosts) {
            for (String scheme : new String[] { "https", "http" }) {
                String cu = scheme + "://" + h + "/";
                String cookies = cm.getCookie(cu);
                if (cookies == null) continue;
                for (String part : cookies.split(";")) {
                    int eq = part.indexOf('=');
                    if (eq <= 0) continue;
                    String name = part.substring(0, eq).trim();
                    if (name.isEmpty()) continue;
                    cm.setCookie(cu, name + "=; Max-Age=0; path=/; expires=Thu, 01 Jan 1970 00:00:00 GMT");
                }
            }
        }
        cm.flush();

        // 3) WebStorage：删掉 host 变体对应的 origin（localStorage/IndexedDB/WebSQL/AppCache）
        WebStorage.getInstance().getOrigins(value -> {
            for (Object key : value.keySet()) {
                String origin = String.valueOf(key);
                String oh = Uri.parse(origin).getHost();
                if (oh != null && hosts.contains(oh.toLowerCase(Locale.ROOT))) {
                    WebStorage.getInstance().deleteOrigin(origin);
                }
            }
            // 4) 各删除都是异步的，稍等再刷新
            uiHandler.postDelayed(() -> {
                if (webView != null) webView.reload();
            }, 800);
            Toast.makeText(MainActivity.this, R.string.clear_site_done, Toast.LENGTH_SHORT).show();
        });
    }

    /** 当前 host 及其 www/裸域变体（两者是不同的 origin，存储互不相通） */
    private static List<String> variantHosts(String host) {
        List<String> list = new ArrayList<>();
        String h = host.toLowerCase(Locale.ROOT);
        list.add(h);
        if (h.startsWith("www.")) {
            String bare = h.substring(4);
            if (!list.contains(bare)) list.add(bare);
        } else if (!list.contains("www." + h)) {
            list.add("www." + h);
        }
        return list;
    }

    /** 收集当前页图片地址，交给缩略图选择页 */
    private void extractImages() {
        if (webView == null || webView.getUrl() == null || isInternalUrl(webView.getUrl())) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        final String pageUrl = webView.getUrl();
        webView.evaluateJavascript(IMAGE_EXTRACT_JS, value -> {
            List<String> urls = new ArrayList<>();
            if (value != null && value.length() > 2) {
                String body = value.substring(1, value.length() - 1)
                    .replace("\\n", "\n")
                    .replace("\\/", "/")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\");
                for (String line : body.split("\n")) {
                    String u = line.trim();
                    if (!u.isEmpty()) urls.add(u);
                }
            }
            if (urls.isEmpty()) {
                Toast.makeText(MainActivity.this, R.string.image_picker_empty, Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(MainActivity.this, ImagePickerActivity.class);
            intent.putStringArrayListExtra("urls", new ArrayList<>(urls));
            intent.putExtra("referer", pageUrl);
            startActivity(intent);
        });
    }

    /** 首页：自定义过就用它，否则用内置起始页 */
    private String homeUrl() {
        String custom = prefs.getString(PREF_HOME, null);
        return (custom == null || custom.isEmpty()) ? HOME_URL : custom;
    }

    private void setHome() {
        String url = webView == null ? null : webView.getUrl();
        if (url == null || isInternalUrl(url)) {
            Toast.makeText(this, R.string.tip_need_page_first, Toast.LENGTH_SHORT).show();
            return;
        }
        prefs.edit().putString(PREF_HOME, url).apply();
        Toast.makeText(this, R.string.tip_home_set, Toast.LENGTH_SHORT).show();
    }

    private void resetHome() {
        prefs.edit().remove(PREF_HOME).apply();
        Toast.makeText(this, R.string.tip_home_reset, Toast.LENGTH_SHORT).show();
        goHome();
    }

    private void shareText(String text) {
        if (TextUtils.isEmpty(text)) return;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(intent, getString(R.string.share_title)));
    }
}
