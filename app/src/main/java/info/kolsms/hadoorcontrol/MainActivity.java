package info.kolsms.hadoorcontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.os.SystemClock;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import android.os.Bundle;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.text.TextWatcher;
import android.text.Editable;
import android.text.InputType;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.DateFormat;

/** Only foreground, explicitly authorized actions can write. */
public final class MainActivity extends Activity {
    private int BG=0xff101d24,CARD=0xff1a2c34,FG=0xffeff8f5,MUTED=0xffaec2c5,GREEN=0xff70e3bd,WARN=0xffffd09b,ERROR=0xffff9999;
    private int buttonColor=0xff30464c,primaryText=0xff12382e;
    private boolean compact,light;
    private String focusedDoor="";
    private HaLiveClient live;
    private boolean liveConnected,liveNeedsRefresh;
    private final LiveReconnectPolicy reconnectPolicy=new LiveReconnectPolicy();
    private boolean reconnectPending,reconnectExhausted;
    private final Runnable reconnect=()->{reconnectPending=false;if(canConnectLive())startLive();};
    private final android.os.Handler liveHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Map<String,LinearLayout> statusViews=new HashMap<>();
    private ServerProfiles session;
    private boolean busy,refreshing;
    private enum Page { HOME, SETTINGS, MANAGE, ABOUT }
    private Page page=Page.HOME;
    private android.window.OnBackInvokedCallback backCallback;
    private PullRefresh pull;
    private FrameLayout refreshIndicator;
    private volatile boolean visible,resumed,commandPending;
    private CancellationSignal biometricCancel;
    private AlertDialog actionDialog,connectionForm,backupDialog;
    private static final int EXPORT_BACKUP=150,IMPORT_BACKUP=151;
    private static final AtomicBoolean COMMAND_RUNNING=new AtomicBoolean(false);
    private static final AtomicLong LAST_COMMAND=new AtomicLong(-10000L);
    private final ActionFeedback actionFeedback=new ActionFeedback();
    // Separate from liveHandler: stopping live updates must not cancel feedback expiry.
    private final android.os.Handler feedbackHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable expireFeedback=()->{
        if(actionFeedback.expire(SystemClock.elapsedRealtime())&&visible&&resumed&&!isFinishing()&&!isDestroyed()&&page==Page.HOME)render();
    };
    private void setActionStatus(String message,ActionFeedback.Kind kind){
        feedbackHandler.removeCallbacks(expireFeedback);
        actionFeedback.set(message,kind,SystemClock.elapsedRealtime());
        if(kind==ActionFeedback.Kind.ACKNOWLEDGED)feedbackHandler.postDelayed(expireFeedback,ActionFeedback.ACKNOWLEDGEMENT_MS);
    }
    private volatile int generation;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private List<HaEntity> entities=Collections.emptyList();
    private String connectionStatus="";
    private LinearLayout content;
    private TextView connectionView;
    private ScrollView scroll;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        String theme=getPreferences(MODE_PRIVATE).getString("theme","dark");
        light="light".equals(theme)||("system".equals(theme)&&(getResources().getConfiguration().uiMode&0x30)==0x10);
        if(light){setTheme(android.R.style.Theme_Material_Light_NoActionBar);BG=0xfff3f6f5;CARD=0xffffffff;FG=0xff152d31;MUTED=0xff4a6265;GREEN=0xff147653;WARN=0xff925000;ERROR=0xffb3261e;buttonColor=0xffdce6e6;primaryText=0xffffffff;}
        compact=getPreferences(MODE_PRIVATE).getBoolean("compact",false);
        super.onCreate(b);
        // Main views are intentionally screenshot-friendly; credentials are protected separately.
        if(SecureStore.exists(this))try{session=SecureStore.load(this);}catch(Exception e){log(DiagnosticHistory.Code.STORAGE_ERROR);connectionStatus=getString(R.string.storage_error);}
        boolean navigation=AccessNavigation.SHOW.equals(getIntent().getAction());
        if(navigation){
            AccessTarget target=AccessTarget.resolve(session,getIntent().getStringExtra("access"));
            if(target==null)toast(R.string.shortcut_missing);
            else try{
                if(!session.credentials.origin.equals(target.server.credentials.origin)){
                    ServerProfiles next=session.select(target.server.credentials.origin);SecureStore.save(this,next);session=next;
                }
                focusedDoor=target.door.id;
            }catch(Exception e){log(DiagnosticHistory.Code.STORAGE_ERROR);toast(R.string.storage_error);}
            // Do not reprocess a previously consumed shortcut when rotating or changing theme.
            setIntent(new android.content.Intent(this,MainActivity.class).setAction(android.content.Intent.ACTION_MAIN));
        }
        updateLauncherEntries();
        // Retire only old simulation preferences; the encrypted real configuration is separate.
        getPreferences(MODE_PRIVATE).edit().remove("demo_selected").remove("demo_profiles").remove("live_mode").apply();
        pull=new PullRefresh(dp(12),dp(64));
        if(b!=null&&!navigation&&focusedDoor.isEmpty())try{page=Page.valueOf(b.getString("page","HOME"));}catch(IllegalArgumentException ignored){}
        if(page==Page.MANAGE&&session==null)page=Page.SETTINGS;
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        content=column();scroll.addView(content);
        FrameLayout root=new FrameLayout(this);root.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
        refreshIndicator=new FrameLayout(this);refreshIndicator.setBackground(shape(CARD,28));refreshIndicator.setElevation(dp(6));
        ProgressBar spinner=new ProgressBar(this);spinner.setIndeterminate(true);
        spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(GREEN));
        spinner.setContentDescription(getString(R.string.refreshing));refreshIndicator.addView(spinner,new FrameLayout.LayoutParams(dp(28),dp(28),Gravity.CENTER));
        FrameLayout.LayoutParams indicatorParams=new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        root.addView(refreshIndicator,indicatorParams);refreshIndicator.setVisibility(android.view.View.GONE);
        setContentView(root);
        if(getWindow().getInsetsController()!=null)getWindow().getInsetsController().setSystemBarsAppearance(light?android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS:0,android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        root.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            content.setPadding(dp(20)+in.left,dp(22)+in.top,dp(20)+in.right,dp(22)+in.bottom);
            indicatorParams.topMargin=in.top+dp(8);refreshIndicator.setLayoutParams(indicatorParams);return i;
        });
        render();updateBackNavigation();
    }
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);
        if(AccessNavigation.SHOW.equals(intent.getAction())){setIntent(intent);recreate();}
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("page",page.name());}
    @Override protected void onStart(){super.onStart();visible=true;if(connectionForm==null)refresh();}
    @Override protected void onResume(){
        super.onResume();resumed=true;if(content!=null)render();
        if(liveNeedsRefresh&&!busy&&connectionForm==null){liveNeedsRefresh=false;refresh();}
        else startLive();
    }
    @Override protected void onPause(){
        resumed=false;if(live!=null||reconnectPending||liveEnabled()){liveNeedsRefresh=true;stopLive();}pull.cancel();if(!refreshing)hideRefreshIndicator();
        if(actionDialog!=null){actionDialog.dismiss();actionDialog=null;}
        if(backupDialog!=null){backupDialog.dismiss();backupDialog=null;}
        if(commandPending){
            generation++;commandPending=false;busy=false;
            entities=Collections.emptyList();connectionStatus=getString(R.string.refresh_after_command);
            setActionStatus(getString(R.string.action_uncertain),ActionFeedback.Kind.WARNING);liveNeedsRefresh=true;
        }
        super.onPause();
    }
    @Override protected void onStop(){
        stopLive();liveNeedsRefresh=false;visible=false;generation++;busy=false;refreshing=false;pull.cancel();hideRefreshIndicator();
        if(biometricCancel!=null){biometricCancel.cancel();biometricCancel=null;}
        entities=Collections.emptyList();connectionStatus="";super.onStop();
    }
    @Override protected void onDestroy(){
        if(android.os.Build.VERSION.SDK_INT>=33&&backCallback!=null)getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);
        feedbackHandler.removeCallbacks(expireFeedback);stopLive();worker.shutdown();super.onDestroy();
    }
    @Override public void onBackPressed(){if(page!=Page.HOME)backPage();else super.onBackPressed();}
    private void updateBackNavigation(){
        if(android.os.Build.VERSION.SDK_INT>=33){
            if(page!=Page.HOME&&backCallback==null){
                backCallback=this::backPage;
                getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,backCallback);
            }else if(page==Page.HOME&&backCallback!=null){
                getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(backCallback);backCallback=null;
            }
        }
    }
    private void backPage(){showPage(page==Page.SETTINGS?Page.HOME:Page.SETTINGS);}
    private void showPage(Page next){
        if(next==Page.MANAGE&&session==null)return;
        if(next!=Page.HOME&&busy&&!refreshing)return;
        page=next;pull.cancel();if(!refreshing)hideRefreshIndicator();render();scroll.scrollTo(0,0);updateBackNavigation();
    }
    private DoorList copy(DoorList d){DoorList c=new DoorList();for(DoorProfile p:d.all())c.add(p);return c;}
    private DoorList current(){return session==null?new DoorList():session.doors;}
    private boolean commitDoors(DoorList updated){
        if(session==null)return false;
        try{ServerProfiles next=session.withDoors(updated);SecureStore.save(this,next);session=next;catalogChanged();stopLive();startLive();return true;}
        catch(Exception e){log(DiagnosticHistory.Code.STORAGE_ERROR);toast(R.string.storage_error);return false;}
    }
    private boolean quickShortcutsEnabled(){return getPreferences(MODE_PRIVATE).getBoolean("quick_shortcuts",false);}
    private void updateLauncherEntries(){LauncherShortcuts.refresh(this,session,quickShortcutsEnabled());}
    private void catalogChanged(){DoorWidgetProvider.catalogChanged(this,session);updateLauncherEntries();}
    private void widgetSnapshot(boolean valid,Set<String> changed){if(visible&&resumed)DoorWidgetProvider.foregroundSnapshot(this,session,entities,changed,valid);}
    private void resetConnectionView(){focusedDoor="";updateLauncherEntries();
        stopLive();generation++;busy=false;refreshing=false;pull.cancel();hideRefreshIndicator();
        feedbackHandler.removeCallbacks(expireFeedback);actionFeedback.clear();entities=Collections.emptyList();connectionStatus="";showPage(Page.HOME);
    }
    private GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void gap(LinearLayout l,int n){l.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    private Button btn(String label,boolean primary){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(primary?primaryText:FG);
        b.setBackground(shape(primary?GREEN:buttonColor,12));b.setMinHeight(dp(48));return b;
    }
    private int label(DoorProfile.Type type){
        switch(type){case BUTTON:return R.string.button_type;case INPUT_BUTTON:return R.string.input_button_type;case LOCK:return R.string.lock_type;case SWITCH:return R.string.switch_type;case SCRIPT:return R.string.script_type;default:return R.string.cover_type;}
    }
    private void toast(int id){Toast.makeText(this,id,Toast.LENGTH_LONG).show();}
    private ImageButton iconButton(int resource,int description){
        ImageButton button=new ImageButton(this);button.setImageResource(resource);button.setImageTintList(android.content.res.ColorStateList.valueOf(FG));
        button.setPadding(dp(12),dp(12),dp(12),dp(12));button.setBackground(shape(buttonColor,12));
        button.setContentDescription(getString(description));return button;
    }
    private void header(int title,boolean home){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
        if(!home){
            ImageButton back=iconButton(R.drawable.ic_back,R.string.back);back.setOnClickListener(v->backPage());
            row.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));
        }
        TextView heading=text(getString(title),home?28:25,FG,true);heading.setAccessibilityHeading(true);LinearLayout.LayoutParams titleSize=new LinearLayout.LayoutParams(0,-2,1);
        if(!home)titleSize.leftMargin=dp(12);row.addView(heading,titleSize);
        if(home){
            ImageButton settings=iconButton(R.drawable.ic_settings,R.string.settings);settings.setEnabled(!busy||refreshing);
            settings.setOnClickListener(v->showPage(Page.SETTINGS));row.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));
        }
        content.addView(row);gap(content,12);
    }
    private void render(){
        content.removeAllViews();statusViews.clear();connectionView=null;
        switch(page){
            case SETTINGS:renderSettings();return;
            case MANAGE:renderManage();return;
            case ABOUT:renderAbout();return;
            default:break;
        }
        header(R.string.app_name,true);
        if(session==null){renderUnconfigured();return;}
        TextView connection=text(connectionStatus.isEmpty()?getString(R.string.not_connected):connectionStatus,14,MUTED,false);
        // Keep a keyboard/TalkBack-accessible refresh action in the status line.
        connection.setContentDescription(connection.getText()+". "+getString(R.string.refresh));
        connection.setOnClickListener(v->refresh());connection.setEnabled(!busy);connection.setFocusable(true);connection.setMinHeight(dp(48));connection.setGravity(Gravity.CENTER_VERTICAL);
        connectionView=connection;content.addView(connection);
        if(!session.others.isEmpty()){
            Button choose=btn(session.displayName()+"  ▾",false);choose.setContentDescription(getString(R.string.switch_server,session.displayName()));choose.setEnabled(!busy);choose.setOnClickListener(v->serverPicker());content.addView(choose);
        }else if(!session.name.isEmpty())content.addView(text(session.name,14,MUTED,true));
        actionFeedback.expire(SystemClock.elapsedRealtime());
        if(!actionFeedback.message().isEmpty()){
            gap(content,10);
            TextView feedback=text(actionFeedback.message(),14,actionFeedback.kind()==ActionFeedback.Kind.WARNING?WARN:MUTED,true);
            feedback.setAccessibilityLiveRegion(android.view.View.ACCESSIBILITY_LIVE_REGION_POLITE);
            content.addView(feedback);
        }
        gap(content,12);TextView doorsHeading=text(getString(R.string.my_doors),22,FG,true);doorsHeading.setAccessibilityHeading(true);content.addView(doorsHeading);gap(content,12);
        List<DoorProfile> list=current().all();
        if(list.isEmpty()){
            LinearLayout empty=emptyCard(R.string.empty_live);gap(empty,16);
            Button manage=btn(getString(R.string.manage_accesses),true);manage.setEnabled(!busy);manage.setOnClickListener(v->showPage(Page.MANAGE));
            empty.addView(manage,new LinearLayout.LayoutParams(-1,-2));content.addView(empty);
        }
        for(DoorProfile p:list){
            LinearLayout card=column();card.setPadding(dp(compact?12:16),dp(compact?10:16),dp(compact?12:16),dp(compact?10:16));card.setBackground(shape(CARD,20));
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
            ImageView image=new ImageView(this);image.setImageResource(profileIcon(p));image.setBackground(shape(0xff14392f,14));head.addView(image,new LinearLayout.LayoutParams(dp(compact?42:54),dp(compact?42:54)));
            LinearLayout titles=column();LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,-2,1);tl.leftMargin=dp(12);
            TextView doorHeading=text(p.name,21,FG,true);doorHeading.setAccessibilityHeading(true);titles.addView(doorHeading);titles.addView(text(getString(label(p.type)),14,MUTED,false));head.addView(titles,tl);card.addView(head);
            LinearLayout states=column();renderStates(states,p);states.setPadding(0,dp(compact?4:10),0,0);
            states.setVisibility(states.getChildCount()==0?android.view.View.GONE:android.view.View.VISIBLE);
            statusViews.put(p.id,states);card.addView(states);
            gap(card,compact?6:12);renderActions(card,p);content.addView(card);gap(content,compact?6:12);
            if(p.id.equals(focusedDoor)&&!busy&&!entities.isEmpty()){focusedDoor="";card.post(()->scroll.smoothScrollTo(0,card.getTop()));}
        }
    }
    private void settingsRow(LinearLayout group,int title,String subtitle,boolean enabled,Runnable action){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(10),dp(16),dp(10));
        row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(light?0x19152d31:0x26eff8f5),null,new android.graphics.drawable.ColorDrawable(0xffffffff)));
        LinearLayout labels=column();labels.addView(text(getString(title),17,FG,true));
        if(!subtitle.isEmpty()){gap(labels,2);labels.addView(text(subtitle,13,MUTED,false));}
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("›",26,MUTED,false);arrow.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);LinearLayout.LayoutParams arrowSize=new LinearLayout.LayoutParams(-2,-2);arrowSize.setMarginStart(dp(12));row.addView(arrow,arrowSize);
        row.setContentDescription(getString(title)+(subtitle.isEmpty()?"":". "+subtitle));
        labels.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        row.setAccessibilityDelegate(new android.view.View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(android.view.View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);info.setClassName(Button.class.getName());
            }
        });
        row.setFocusable(true);row.setMinimumHeight(dp(48));row.setEnabled(enabled);row.setAlpha(enabled?1f:0.55f);row.setOnClickListener(v->{if(enabled)action.run();});row.setEnabled(enabled);
        if(group.getChildCount()>0){
            android.view.View divider=new android.view.View(this);
            divider.setBackgroundColor(light?0xffdce6e6:0xff30464c);
            divider.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));
            line.setMarginStart(dp(16));line.setMarginEnd(dp(16));group.addView(divider,line);
        }
        group.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }
    private AlertDialog.Builder dialogBuilder(){return new AlertDialog.Builder(this,light?R.style.DoorDialogLight:R.style.DoorDialogDark);}
    private LinearLayout settingsGroup(){
        LinearLayout group=column();group.setBackground(shape(CARD,16));group.setClipToOutline(true);
        content.addView(group,new LinearLayout.LayoutParams(-1,-2));gap(content,12);return group;
    }
    private LinearLayout section(int title){
        TextView heading=text(getString(title),14,MUTED,true);heading.setAccessibilityHeading(true);
        content.addView(heading);gap(content,6);return settingsGroup();
    }
    private void renderSettings(){
        header(R.string.settings,false);
        LinearLayout group=section(R.string.section_connection);
        settingsRow(group,R.string.connection,session==null?getString(R.string.not_configured):connectionStatus.isEmpty()?getString(R.string.not_connected):connectionStatus,!busy,()->connectionDialog());
        if(session!=null)settingsRow(group,R.string.servers,session.displayName()+" · "+getString(R.string.server_count,session.all().size()),!busy,this::serverPicker);
        if(session!=null)settingsRow(group,R.string.refresh,"",!busy,()->refresh());
        if(session!=null)settingsRow(group,R.string.live_status,getString(liveEnabled()?R.string.enabled:R.string.disabled),!busy,()->{
            getPreferences(MODE_PRIVATE).edit().putBoolean("live_status",!liveEnabled()).apply();stopLive();liveNeedsRefresh=false;refresh();
        });
        group=section(R.string.section_accesses);
        settingsRow(group,R.string.manage_accesses,session==null?getString(R.string.connect):getString(R.string.access_count,current().all().size()),session!=null&&!busy,()->showPage(Page.MANAGE));
        group=section(R.string.section_appearance);
        settingsRow(group,R.string.appearance,"",!busy,this::appearance);
        settingsRow(group,R.string.haptic,getString(hapticEnabled()?R.string.enabled:R.string.disabled),!busy,()->{
            getPreferences(MODE_PRIVATE).edit().putBoolean("haptic",!hapticEnabled()).apply();render();
        });
        settingsRow(group,R.string.backup,"",!busy,this::backupMenu);
        group=section(R.string.section_launcher);
        settingsRow(group,R.string.widget_label,"",true,this::widgetInfo);
        settingsRow(group,R.string.quick_shortcuts,getString(quickShortcutsEnabled()?R.string.enabled:R.string.disabled),!busy,this::quickShortcutSettings);
        group=section(R.string.section_support);
        settingsRow(group,R.string.diagnostics,"",!busy,this::diagnostics);
        settingsRow(group,R.string.updates,"GitHub",!busy,this::checkUpdate);
        settingsRow(group,R.string.about,versionLabel(),true,()->showPage(Page.ABOUT));
    }
    private void widgetInfo(){
        dialogBuilder().setTitle(R.string.widget_label).setMessage(R.string.widget_instructions).setPositiveButton(android.R.string.ok,null).show();
    }
    private void quickShortcutSettings(){
        if(busy)return;
        LinearLayout l=form();l.addView(text(getString(R.string.quick_shortcuts_help),14,MUTED,false));gap(l,8);
        CheckBox enable=new CheckBox(this);enable.setText(R.string.quick_shortcuts);enable.setChecked(quickShortcutsEnabled());l.addView(enable);
        dialogBuilder().setTitle(R.string.quick_shortcuts).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,(d,w)->{
            if(busy)return;getPreferences(MODE_PRIVATE).edit().putBoolean("quick_shortcuts",enable.isChecked()).apply();updateLauncherEntries();render();
        }).show();
    }
    private void renderManage(){
        header(R.string.manage_accesses,false);
        if(session==null){settingsRow(settingsGroup(),R.string.connect,"",!busy,()->connectionDialog());return;}
        List<DoorProfile> list=current().all();
        if(list.isEmpty()){content.addView(emptyCard(R.string.empty_live));gap(content,12);}
        else if(list.size()>1){content.addView(text(getString(R.string.reorder_hint),13,MUTED,false));gap(content,12);}
        for(int i=0;i<list.size();i++){
            DoorProfile p=list.get(i);LinearLayout card=column();card.setPadding(dp(16),dp(14),dp(16),dp(14));card.setBackground(shape(CARD,16));
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout names=column();names.addView(text(p.name,18,FG,true));names.addView(text(getString(label(p.type)),13,MUTED,false));
            LinearLayout.LayoutParams namesSize=new LinearLayout.LayoutParams(0,-2,1);if(list.size()>1)namesSize.rightMargin=dp(12);head.addView(names,namesSize);
            if(list.size()>1){
                ImageButton drag=iconButton(R.drawable.ic_drag,R.string.drag_access);drag.setEnabled(!busy);
                drag.setOnLongClickListener(v->!busy&&page==Page.MANAGE&&v.startDragAndDrop(android.content.ClipData.newPlainText("",""),new android.view.View.DragShadowBuilder(card),p.id,0));
                head.addView(drag,new LinearLayout.LayoutParams(dp(48),dp(48)));
                card.setOnDragListener((v,event)->{
                    if(!(event.getLocalState() instanceof String)||page!=Page.MANAGE||busy)return false;
                    switch(event.getAction()){
                        case android.view.DragEvent.ACTION_DRAG_STARTED:return true;
                        case android.view.DragEvent.ACTION_DRAG_ENTERED:card.setBackground(shape(0xff30464c,16));return true;
                        case android.view.DragEvent.ACTION_DRAG_EXITED:case android.view.DragEvent.ACTION_DRAG_ENDED:card.setBackground(shape(CARD,16));return true;
                        case android.view.DragEvent.ACTION_DROP:
                            String source=(String)event.getLocalState();card.setBackground(shape(CARD,16));
                            if(!source.equals(p.id))card.post(()->{if(page==Page.MANAGE&&!busy)reorder(source,p.id);});return true;
                        default:return true;
                    }
                });
            }
            card.addView(head);gap(card,12);
            LinearLayout actions=new LinearLayout(this);
            Button edit=btn(getString(R.string.edit),false);edit.setEnabled(!busy);edit.setOnClickListener(v->editor(p));actions.addView(edit,new LinearLayout.LayoutParams(0,-2,1));
            // Accessible alternatives to dragging, visible only in management.
            if(list.size()>1){
                Button up=btn("↑",false);up.setContentDescription(getString(R.string.move_up));up.setEnabled(i>0&&!busy);up.setOnClickListener(v->move(p.id,-1));
                Button down=btn("↓",false);down.setContentDescription(getString(R.string.move_down));down.setEnabled(i+1<list.size()&&!busy);down.setOnClickListener(v->move(p.id,1));
                for(Button b:new Button[]{up,down}){LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(48),-2);size.leftMargin=dp(6);actions.addView(b,size);}
            }
            card.addView(actions);content.addView(card);gap(content,12);
        }
        Button add=btn("+ "+getString(R.string.add),true);add.setEnabled(!busy);add.setOnClickListener(v->editor(null));content.addView(add);
        gap(content,10);Button refresh=btn(getString(R.string.refresh),false);refresh.setEnabled(!busy);refresh.setOnClickListener(v->refresh());content.addView(refresh);
    }
    private void renderAbout(){
        header(R.string.about,false);
        content.addView(text(getString(R.string.app_name),23,FG,true));gap(content,6);content.addView(text(versionLabel(),15,MUTED,false));
        gap(content,12);content.addView(text(getString(R.string.about_description),15,FG,false));gap(content,12);
        Button source=btn("GitHub · Apache-2.0",false);source.setOnClickListener(v->{
            try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/KoLSMS/ha-door-control")));}
            catch(android.content.ActivityNotFoundException e){toast(R.string.browser_unavailable);}
        });content.addView(source);
    }
    private LinearLayout emptyCard(int description){
        LinearLayout card=column();card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(20),dp(24),dp(20),dp(24));card.setBackground(shape(CARD,20));
        ImageView image=new ImageView(this);image.setImageResource(R.drawable.door);
        image.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(image,new LinearLayout.LayoutParams(dp(54),dp(54)));gap(card,12);
        TextView title=text(getString(R.string.no_accesses),18,FG,true);title.setGravity(Gravity.CENTER);card.addView(title);
        gap(card,6);TextView hint=text(getString(description),15,MUTED,false);hint.setGravity(Gravity.CENTER);card.addView(hint);
        return card;
    }
    private void renderUnconfigured(){
        content.addView(text(getString(R.string.not_configured),14,MUTED,true));
        if(!connectionStatus.isEmpty()){gap(content,8);content.addView(text(connectionStatus,13,WARN,false));}
        gap(content,22);content.addView(text(getString(R.string.my_doors),22,FG,true));gap(content,12);
        LinearLayout card=emptyCard(R.string.setup_hint);gap(card,18);
        Button connect=btn(getString(R.string.connect),true);connect.setEnabled(!busy);connect.setOnClickListener(v->connectionDialog());
        card.addView(connect,new LinearLayout.LayoutParams(-1,-2));content.addView(card);
    }
    private String versionLabel(){
        try{return getString(R.string.version_format,getPackageManager().getPackageInfo(getPackageName(),0).versionName);}
        catch(android.content.pm.PackageManager.NameNotFoundException e){return getString(R.string.app_name);}
    }
    private int profileIcon(DoorProfile p){return AccessIcons.icon(p);}
    private int iconFor(DoorProfile.Icon icon,DoorProfile.Type type){return AccessIcons.icon(icon,type);}
    private void openUrl(String address){
        try{startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(address)));}
        catch(android.content.ActivityNotFoundException|SecurityException e){toast(R.string.browser_unavailable);}
    }
    private void serverPicker(){
        if(session==null||busy)return;
        List<ServerProfiles> all=session.all();
        String[] names=new String[all.size()+1];for(int i=0;i<all.size();i++)names[i]=(i==0?"✓  ":"")+all.get(i).displayName();
        names[all.size()]=getString(R.string.add_server);
        dialogBuilder().setTitle(R.string.servers).setItems(names,(d,i)->{
            if(busy)return;if(i==all.size()){connectionDialog(true);return;}if(i==0)return;
            try{ServerProfiles next=session.select(all.get(i).credentials.origin);SecureStore.save(this,next);session=next;resetConnectionView();refresh();}
            catch(Exception e){log(DiagnosticHistory.Code.STORAGE_ERROR);toast(R.string.storage_error);}
        }).setNegativeButton(R.string.cancel,null).setNeutralButton(R.string.rename_server,(d,w)->renameServer()).show();
    }
    private void renameServer(){
        if(session==null||busy)return;
        LinearLayout l=form();fieldLabel(l,R.string.server_name);EditText name=new EditText(this);name.setSingleLine(true);name.setText(session.name);name.setHint(R.string.server_name_hint);l.addView(name);
        final ServerProfiles original=session;
        AlertDialog d=dialogBuilder().setTitle(R.string.rename_server).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,null).create();d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(busy||session!=original){d.dismiss();return;}
            try{ServerProfiles next=session.withName(name.getText().toString());SecureStore.save(this,next);session=next;catalogChanged();d.dismiss();render();}
            catch(IllegalArgumentException ex){name.setError(getString(R.string.server_name_invalid));}
            catch(Exception ex){log(DiagnosticHistory.Code.STORAGE_ERROR);toast(R.string.storage_error);}
        });
    }
    private boolean hapticEnabled(){return getPreferences(MODE_PRIVATE).getBoolean("haptic",false);}
    private void appearance(){
        LinearLayout l=form();Spinner mode=new Spinner(this);mode.setMinimumHeight(dp(48));
        mode.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,getResources().getStringArray(R.array.themes)));
        String[] keys={"dark","light","system"};String selected=getPreferences(MODE_PRIVATE).getString("theme","dark");
        for(int i=0;i<keys.length;i++)if(keys[i].equals(selected))mode.setSelection(i);
        fieldLabel(l,R.string.theme);l.addView(mode);
        CheckBox size=new CheckBox(this);size.setText(R.string.compact);size.setChecked(compact);l.addView(size);
        dialogBuilder().setTitle(R.string.appearance).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,(d,w)->{
            if(busy)return;getPreferences(MODE_PRIVATE).edit().putString("theme",keys[mode.getSelectedItemPosition()]).putBoolean("compact",size.isChecked()).commit();recreate();
        }).show();
    }
    private void checkUpdate(){
        if(busy)return;int g=++generation;busy=true;render();
        worker.execute(()->{
            String latest=null;
            try{latest=ReleaseCheck.latest();}catch(Exception ignored){}
            final String tag=latest;
            runOnUiThread(()->{
                if(g!=generation||!visible||isFinishing()||isDestroyed())return;busy=false;render();if(live==null&&!reconnectPending)startLive();
                String message;
                if(tag==null){log(DiagnosticHistory.Code.UPDATE_ERROR);message=getString(R.string.update_failed);}
                else try{String installed=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
                    message=getString(ReleaseCheck.newer(tag,installed)?R.string.update_available:R.string.update_current,tag);
                }catch(Exception e){message=getString(R.string.update_failed);}
                dialogBuilder().setTitle(R.string.updates).setMessage(message).setNegativeButton(R.string.cancel,null)
                    .setPositiveButton(R.string.open_github,(d,w)->openUrl("https://github.com/KoLSMS/ha-door-control/releases/latest")).show();
            });
        });
    }
    private void diagnostics(){
        String details=(session==null?getString(R.string.not_configured):connectionStatus)+"\n\n"+getString(R.string.entity_count,entities.size())+"\n"+getString(R.string.live_status)+": "+getString(liveConnected?R.string.enabled:R.string.disabled)+"\n"+versionLabel();
        dialogBuilder().setTitle(R.string.diagnostics).setMessage(details).setNegativeButton(R.string.cancel,null)
            .setNeutralButton(R.string.error_log,(d,w)->showErrorLog()).setPositiveButton(R.string.refresh,(d,w)->refresh()).show();
    }
    private void log(DiagnosticHistory.Code code){DiagnosticLog.record(this,code);}
    private String diagnosticReport(){
        StringBuilder report=new StringBuilder("HA Door Control — "+versionLabel()+"\nUTC / technical codes only\n");
        java.text.SimpleDateFormat format=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        String history=DiagnosticLog.read(this);
        for(String row:history.split("\n")){
            String[] parts=row.split(" ");
            if(parts.length==2)report.append(format.format(new Date(Long.parseLong(parts[0])*60000L))).append("  ").append(parts[1]).append("\n");
        }
        return report.toString();
    }
    private void showErrorLog(){
        String history=DiagnosticLog.read(this);
        LinearLayout l=form();l.addView(text(getString(R.string.log_privacy),14,MUTED,false));gap(l,12);
        TextView entries=text(history.isEmpty()?getString(R.string.log_empty):diagnosticReport(),13,FG,false);
        entries.setTextIsSelectable(true);l.addView(entries);
        dialogBuilder().setTitle(R.string.error_log).setView(wrap(l)).setNegativeButton(R.string.cancel,null)
            .setNeutralButton(R.string.log_clear,(d,w)->dialogBuilder().setMessage(R.string.log_clear_question)
                .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.log_clear,(dd,ww)->{DiagnosticLog.clear(this);showErrorLog();}).show())
            .setPositiveButton(R.string.log_export,(d,w)->exportLog()).show();
    }
    private void exportLog(){
        android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(android.content.Intent.EXTRA_TITLE,"HA-Door-Control-diagnostics.txt");
        try{startActivityForResult(intent,140);}catch(android.content.ActivityNotFoundException e){toast(R.string.log_export_failed);}
    }
    private void backupMenu(){
        if(busy)return;
        LinearLayout l=form();l.addView(text(getString(R.string.backup_help),14,MUTED,false));gap(l,12);
        Button export=btn(getString(R.string.backup_export),false),restore=btn(getString(R.string.backup_import),false);
        export.setEnabled(session!=null);l.addView(export);gap(l,8);l.addView(restore);
        AlertDialog d=dialogBuilder().setTitle(R.string.backup).setView(wrap(l)).setNegativeButton(R.string.cancel,null).create();
        export.setOnClickListener(v->{d.dismiss();chooseBackupFile(true);});restore.setOnClickListener(v->{d.dismiss();chooseBackupFile(false);});d.show();
    }
    private void chooseBackupFile(boolean export){
        if(busy||export&&session==null)return;
        android.content.Intent intent=new android.content.Intent(export?android.content.Intent.ACTION_CREATE_DOCUMENT:android.content.Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType(export?"application/octet-stream":"*/*");
        if(export)intent.putExtra(android.content.Intent.EXTRA_TITLE,"HA-Door-Control.hadbackup");
        try{startActivityForResult(intent,export?EXPORT_BACKUP:IMPORT_BACKUP);}catch(android.content.ActivityNotFoundException ex){toast(R.string.backup_failed);}
    }
    private EditText passwordField(LinearLayout l,int label){
        fieldLabel(l,label,true);EditText field=new EditText(this);
        field.setSingleLine(true);field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(256)});
        field.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setImportantForContentCapture(android.view.View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);field.setSaveEnabled(false);l.addView(field);return field;
    }
    private char[] passwordChars(EditText field){
        Editable value=field.getText();char[] chars=new char[value.length()];value.getChars(0,value.length(),chars,0);return chars;
    }
    private void backupPassword(android.net.Uri uri,boolean exporting){
        if(exporting&&session==null)return;
        LinearLayout l=form();l.addView(text(getString(exporting?R.string.backup_password_help:R.string.backup_enter_password),14,MUTED,false));
        EditText password=passwordField(l,R.string.backup_password);
        EditText repeat=exporting?passwordField(l,R.string.backup_repeat):null;
        AlertDialog d=dialogBuilder().setTitle(exporting?R.string.backup_export:R.string.backup_import).setView(wrap(l))
            .setNegativeButton(R.string.cancel,null).setPositiveButton(exporting?R.string.backup_export:R.string.backup_import,null).create();
        backupDialog=d;d.setOnDismissListener(x->{password.getText().clear();if(repeat!=null)repeat.getText().clear();if(backupDialog==d)backupDialog=null;});
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(busy){toast(R.string.backup_wait);return;}
            if(!visible||!resumed||deviceLocked()){toast(R.string.unlock_phone);return;}
            char[] pass=passwordChars(password);
            if(pass.length<12){Arrays.fill(pass,'\0');password.setError(getString(R.string.backup_password_short));return;}
            if(repeat!=null){
                char[] again=passwordChars(repeat);boolean same=Arrays.equals(pass,again);Arrays.fill(again,'\0');
                if(!same){Arrays.fill(pass,'\0');repeat.setError(getString(R.string.backup_password_mismatch));return;}
            }
            d.dismiss();runBackup(uri,exporting,pass);
        });
    }
    private byte[] readBackup(android.net.Uri uri)throws Exception{
        try(java.io.InputStream in=getContentResolver().openInputStream(uri);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            if(in==null)throw new java.io.IOException();
            byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(n==0)continue;if(out.size()+n>BackupCrypto.MAX_FILE)throw new java.io.IOException();out.write(buf,0,n);}return out.toByteArray();
        }
    }
    private void runBackup(android.net.Uri uri,boolean exporting,char[] password){
        if(busy||!visible||!resumed||exporting&&session==null){Arrays.fill(password,'\0');return;}
        final BackupConfig source=exporting?new BackupConfig(session,getPreferences(MODE_PRIVATE).getString("theme","dark"),compact,liveEnabled(),hapticEnabled()):null;
        stopLive();busy=true;int g=++generation;render();
        worker.execute(()->{
            BackupConfig restored=null;boolean success=false;byte[] plain=null;
            try{
                if(exporting){
                    plain=source.encode();byte[] encrypted=BackupCrypto.encrypt(plain,password);
                    try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new java.io.IOException();out.write(encrypted);}
                }else{plain=BackupCrypto.decrypt(readBackup(uri),password);restored=BackupConfig.decode(plain);}
                success=true;
            }catch(Exception ex){/* Never log the exception or backup content. */}
            finally{Arrays.fill(password,'\0');if(plain!=null)Arrays.fill(plain,(byte)0);}
            final boolean ok=success;final BackupConfig candidate=restored;
            runOnUiThread(()->{
                if(g!=generation||!visible||!resumed||isFinishing()||isDestroyed()){if(g==generation){busy=false;}return;}
                busy=false;render();startLive();
                if(!ok){toast(exporting?R.string.backup_failed:R.string.backup_invalid);return;}
                if(exporting)toast(R.string.backup_saved);else confirmRestore(candidate);
            });
        });
    }
    private void confirmRestore(BackupConfig config){
        AlertDialog d=dialogBuilder().setTitle(R.string.backup_restore_title)
            .setMessage(getString(R.string.backup_restore_question,config.session.all().size(),config.accessCount()))
            .setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.backup_restore_title,(dialog,w)->{
                if(busy||!visible||!resumed||deviceLocked())return;
                try{
                    // Authenticate/decode and explicitly confirm before touching the local configuration.
                    SecureStore.save(this,config.session);session=config.session;
                    boolean saved=getPreferences(MODE_PRIVATE).edit().putString("theme",config.theme).putBoolean("compact",config.compact)
                        .putBoolean("live_status",config.live).putBoolean("haptic",config.haptic).putBoolean("quick_shortcuts",false).commit();
                    catalogChanged();resetConnectionView();toast(saved?R.string.backup_restored:R.string.backup_partial);recreate();
                }catch(Exception ex){log(DiagnosticHistory.Code.STORAGE_ERROR);toast(R.string.storage_error);}
            }).create();
        backupDialog=d;d.setOnDismissListener(x->{if(backupDialog==d)backupDialog=null;});d.show();
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null)return;
        if(request==EXPORT_BACKUP||request==IMPORT_BACKUP){backupPassword(data.getData(),request==EXPORT_BACKUP);return;}
        if(request!=140)return;
        final android.net.Uri uri=data.getData();final byte[] report=diagnosticReport().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        worker.execute(()->{
            boolean ok=false;
            try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                if(out!=null){out.write(report);ok=true;}
            }catch(Exception ignored){ok=false;}
            final boolean saved=ok;runOnUiThread(()->{if(!isDestroyed())toast(saved?R.string.log_exported:R.string.log_export_failed);});
        });
    }
    private void pinShortcut(DoorProfile p){
        android.content.pm.ShortcutManager manager=getSystemService(android.content.pm.ShortcutManager.class);
        if(manager==null||!manager.isRequestPinShortcutSupported()){toast(R.string.shortcut_unavailable);return;}
        try{
            if(AccessTarget.resolve(session,p.id)==null||!manager.requestPinShortcut(LauncherShortcuts.info(this,p,p.id,0),null))toast(R.string.shortcut_unavailable);
        }catch(RuntimeException e){toast(R.string.shortcut_unavailable);}
    }
    private boolean liveEnabled(){return getPreferences(MODE_PRIVATE).getBoolean("live_status",false);}
    private void stopLive(){
        HaLiveClient current=live;live=null;liveConnected=false;
        liveHandler.removeCallbacksAndMessages(null);reconnectPending=false;reconnectExhausted=false;reconnectPolicy.reset();
        if(current!=null)current.close();
    }
    private boolean canConnectLive(){
        return session!=null&&visible&&resumed&&!busy&&!isFinishing()&&!isDestroyed()&&liveEnabled()&&live==null&&connectionForm==null;
    }
    private void scheduleReconnect(){
        if(!visible||!resumed||!liveEnabled()||connectionForm!=null||session==null)return;
        long delay=reconnectPolicy.nextDelay();
        if(delay<0){reconnectExhausted=true;log(DiagnosticHistory.Code.LIVE_RETRY_LIMIT);connectionStatus=getString(R.string.live_disconnected);return;}
        reconnectPending=true;connectionStatus=getString(R.string.live_retrying);
        liveHandler.postDelayed(reconnect,delay);
    }
    private void startLive(){
        if(!canConnectLive()||reconnectPending||reconnectExhausted)return;
        Set<String> watched=new HashSet<>();
        for(DoorProfile p:current().all())Collections.addAll(watched,p.entity,p.contactEntity,p.lockEntity,p.availabilityEntity,p.batteryEntity);
        watched.remove("");if(watched.isEmpty())return;
        final HaLiveClient client=new HaLiveClient(session.credentials,watched);
        final LiveUpdateQueue queue=new LiveUpdateQueue();
        live=client;liveNeedsRefresh=false;
        // A burst of state_changed messages schedules at most one main-thread delivery.
        final Runnable deliver=()->applyLiveBatch(client,queue.drain());
        client.start(new HaLiveClient.Listener(){
            public void snapshot(List<HaEntity> list){if(queue.snapshot(list))liveHandler.postDelayed(deliver,100);}
            public void changed(String id,HaEntity state){if(queue.changed(id,state))liveHandler.postDelayed(deliver,100);}
            public void disconnected(){if(queue.disconnect())liveHandler.postDelayed(deliver,100);}
        });
    }
    private void applyLiveBatch(HaLiveClient client,LiveUpdateQueue.Batch batch){
        if(live!=client||!visible||!resumed||isFinishing()||isDestroyed()||session==null)return;
        if(batch.disconnected){
            live=null;
            entities=Collections.emptyList();
            liveConnected=false;connectionStatus=getString(R.string.live_disconnected);
            log(DiagnosticHistory.Code.LIVE_LOST);scheduleReconnect();widgetSnapshot(false,null);
            updateConnectionLine();updateLiveRows(null);return;
        }
        Set<String> changed=new HashSet<>();
        if(batch.snapshot!=null){
            entities=new ArrayList<>(batch.snapshot);liveConnected=true;connectionStatus=getString(R.string.live_connected);
            updateConnectionLine();
        }
        if(!batch.changes.isEmpty()){
            Map<String,HaEntity> next=new LinkedHashMap<>();
            for(HaEntity entity:entities)next.put(entity.id,entity);
            for(Map.Entry<String,HaEntity> entry:batch.changes.entrySet()){
                String id=entry.getKey();HaEntity old=next.get(id),value=entry.getValue();
                if(value==null)next.remove(id);else next.put(id,value);
                if(!sameDisplayedState(old,value))changed.add(id);
            }
            entities=new ArrayList<>(next.values());
        }
        if(batch.snapshot!=null){widgetSnapshot(true,null);updateLiveRows(null);}
        else if(!changed.isEmpty()){widgetSnapshot(true,changed);updateLiveRows(changed);}
    }
    private static boolean sameDisplayedState(HaEntity a,HaEntity b){
        return a==b||(a!=null&&b!=null&&Objects.equals(a.state,b.state)&&a.features==b.features&&Objects.equals(a.unit,b.unit)&&Objects.equals(a.deviceClass,b.deviceClass));
    }
    private void updateConnectionLine(){
        if(page==Page.SETTINGS){render();return;}
        if(page==Page.HOME&&connectionView!=null){
            connectionView.setText(connectionStatus);connectionView.setContentDescription(connectionStatus+". "+getString(R.string.refresh));
        }
    }
    private void updateLiveRows(Set<String> changed){
        if(page!=Page.HOME)return;
        for(DoorProfile p:current().all()){
            if(changed!=null&&!changed.contains(p.entity)&&!changed.contains(p.lockEntity)&&!changed.contains(p.contactEntity)&&!changed.contains(p.availabilityEntity)&&!changed.contains(p.batteryEntity))continue;
            LinearLayout row=statusViews.get(p.id);
            if(row!=null){row.removeAllViews();renderStates(row,p);row.setVisibility(row.getChildCount()==0?android.view.View.GONE:android.view.View.VISIBLE);}
        }
    }
    private void move(String id,int d){if(busy||page!=Page.MANAGE)return;DoorList list=copy(current());list.move(id,d);if(commitDoors(list))render();}
    private void reorder(String source,String target){DoorList list=copy(current());if(list.reorder(source,target)&&commitDoors(list))render();}
    private HaEntity entity(String id){for(HaEntity e:entities)if(e.id.equals(id))return e;return null;}
    private int stateLabel(AccessStatus state){
        switch(state){
            case AVAILABLE:return R.string.available;case UNAVAILABLE:return R.string.unavailable;
            case OPEN:return R.string.open_state;case CLOSED:return R.string.closed;
            case LOCKED:return R.string.locked;case UNLOCKED:return R.string.unlocked;
            case JAMMED:return R.string.jammed;case OPENING:return R.string.opening;
            case CLOSING:return R.string.closing;case LOCKING:return R.string.locking;
            case UNLOCKING:return R.string.unlocking;default:return R.string.unknown;
        }
    }
    private void stateRow(LinearLayout card,int label,AccessStatus state){
        stateRow(card,label,getString(stateLabel(state)),state.positive()?GREEN:state.error()?ERROR:WARN);
    }
    private void stateRow(LinearLayout card,int label,String status,int color){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);
        boolean stacked=getResources().getConfiguration().fontScale>1.3f||getResources().getConfiguration().screenWidthDp<320;
        TextView name=text(getString(label),14,MUTED,false);
        TextView value=text(status,14,color,true);
        if(stacked){row.setOrientation(LinearLayout.VERTICAL);row.addView(name);row.addView(value);gap(row,4);card.addView(row);return;}
        value.setGravity(Gravity.END);
        row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,-2,1);size.leftMargin=dp(8);
        row.addView(value,size);card.addView(row);
    }
    private void renderStates(LinearLayout card,DoorProfile p){
        AccessStatus device=AccessStatus.device(entity(p.entity),p.type);
        if(device!=AccessStatus.AVAILABLE)stateRow(card,R.string.device_status,device);
        String lock=p.type==DoorProfile.Type.LOCK?p.entity:p.lockEntity;
        if(!lock.isEmpty())stateRow(card,R.string.status_lock,AccessStatus.lock(entity(lock)));
        if(!p.contactEntity.isEmpty())stateRow(card,R.string.status_position,AccessStatus.contact(entity(p.contactEntity),p.contactInverted));
        else if(p.type==DoorProfile.Type.COVER)stateRow(card,R.string.status_position,AccessStatus.cover(entity(p.entity)));
        if(!p.availabilityEntity.isEmpty())stateRow(card,R.string.status_availability,AccessStatus.availability(entity(p.availabilityEntity),p.availabilityInverted));
        if(!p.batteryEntity.isEmpty()){
            HaEntity battery=entity(p.batteryEntity);Double percent=battery==null?null:battery.batteryPercent();
            if(percent==null)stateRow(card,R.string.battery_level,battery!=null&&"unavailable".equals(battery.state)?AccessStatus.UNAVAILABLE:AccessStatus.UNKNOWN);
            else {java.text.NumberFormat fmt=java.text.NumberFormat.getPercentInstance();fmt.setMaximumFractionDigits(1);
                stateRow(card,R.string.battery_level,fmt.format(percent/100.0),percent<=20?WARN:FG);}
        }
    }
    private int actionLabel(DoorAction action){
        switch(action){
            case PRESS:case PRESS_HELPER:case OPEN_LOCK:case OPEN_COVER:return R.string.open_door;
            case UNLOCK:return R.string.unlock_action;case LOCK:return R.string.lock_action;
            case SWITCH_ON:return R.string.relay_on;case SCRIPT_RUN:return R.string.run_script;
            case STOP_COVER:return R.string.stop_cover;default:return R.string.close_cover;
        }
    }
    private int actionIcon(DoorAction action){
        switch(action){
            case UNLOCK:return R.drawable.ic_unlock;
            case LOCK:return R.drawable.ic_lock;
            case CLOSE_COVER:return R.drawable.ic_close;case STOP_COVER:return R.drawable.ic_stop;
            case SWITCH_ON:return R.drawable.ic_power;
            case SCRIPT_RUN:return R.drawable.ic_play;
            default:return R.drawable.ic_open;
        }
    }
    private void renderActions(LinearLayout card,DoorProfile p){
        DoorAction[] actions;
        switch(p.type){
            case BUTTON:actions=new DoorAction[]{DoorAction.PRESS};break;
            case INPUT_BUTTON:actions=new DoorAction[]{DoorAction.PRESS_HELPER};break;
            case LOCK:actions=new DoorAction[]{DoorAction.OPEN_LOCK,DoorAction.UNLOCK,DoorAction.LOCK};break;
            case SWITCH:actions=new DoorAction[]{DoorAction.SWITCH_ON};break;
            case SCRIPT:actions=new DoorAction[]{DoorAction.SCRIPT_RUN};break;
            default:actions=new DoorAction[]{DoorAction.OPEN_COVER,DoorAction.STOP_COVER,DoorAction.CLOSE_COVER};
        }
        HaEntity state=entity(p.entity);
        List<DoorAction> shown=new ArrayList<>();
        for(DoorAction action:actions){
            if(action==DoorAction.OPEN_LOCK&&state!=null&&(state.features&1)==0){
                card.addView(text(getString(R.string.lock_open_unavailable),12,WARN,false));gap(card,6);continue;
            }
            if(action==DoorAction.STOP_COVER&&(state==null||!action.supports(state.state,state.features)))continue;
            if((action==DoorAction.OPEN_COVER||action==DoorAction.CLOSE_COVER)&&state!=null&&!action.supports(state.state,state.features))continue;
            shown.add(action);
        }
        if(shown.isEmpty())return;
        // Keep full-size touch targets and readable labels at large accessibility font sizes.
        float usable=getResources().getConfiguration().screenWidthDp-72;
        boolean horizontal=shown.size()>1&&usable>=shown.size()*88*Math.max(1f,getResources().getConfiguration().fontScale)+6*(shown.size()-1);
        LinearLayout group=new LinearLayout(this);group.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        for(int i=0;i<shown.size();i++){
            DoorAction action=shown.get(i);
            // Neutral action buttons: colors communicate reported states, not commands.
            Button b=btn(getString(actionLabel(action)),false);
            b.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(light?0x33000000:0x33ffffff),
                shape(buttonColor,12),shape(0xffffffff,12)));
            b.setFilterTouchesWhenObscured(true);b.setEnabled(!busy&&!COMMAND_RUNNING.get());
            b.setContentDescription(p.name+" · "+getString(actionLabel(action)));
            b.setOnClickListener(v->{if(hapticEnabled())v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);chooseAction(p,action);});
            b.setMinWidth(0);b.setMinimumWidth(0);b.setTextSize(14);b.setGravity(Gravity.CENTER);
            b.setPadding(dp(6),dp(compact?6:10),dp(6),dp(compact?6:10));
            b.setCompoundDrawablePadding(dp(5));
            b.setCompoundDrawablesWithIntrinsicBounds(0,actionIcon(action),0,0);
            b.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(FG));
            LinearLayout.LayoutParams size=horizontal?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,-2);
            if(i>0){if(horizontal)size.leftMargin=dp(6);else size.topMargin=dp(6);}
            group.addView(b,size);
        }
        card.addView(group,new LinearLayout.LayoutParams(-1,-2));
    }
    private boolean deviceLocked(){
        KeyguardManager k=getSystemService(KeyguardManager.class);
        return k==null||k.isDeviceLocked()||k.isKeyguardLocked();
    }
    private boolean canStart(){
        if(page!=Page.HOME||session==null||busy||!visible||!resumed||isFinishing()||isDestroyed())return false;
        if(deviceLocked()){toast(R.string.unlock_phone);return false;}
        if(COMMAND_RUNNING.get()||SystemClock.elapsedRealtime()-LAST_COMMAND.get()<2500){toast(R.string.command_blocked);return false;}
        return true;
    }
    private int confirmationMessage(DoorAction action){
        switch(action){
            case PRESS:case PRESS_HELPER:case OPEN_LOCK:case OPEN_COVER:return R.string.confirm_open;
            case UNLOCK:return R.string.confirm_unlock;
            case LOCK:return R.string.confirm_lock;
            case SWITCH_ON:return R.string.confirm_relay;
            case SCRIPT_RUN:return R.string.confirm_script;
            case CLOSE_COVER:return R.string.confirm_close;
            case STOP_COVER:return R.string.confirm_stop;
            default:throw new IllegalArgumentException("Unrecognized action");
        }
    }
    private void chooseAction(DoorProfile p,DoorAction action){
        if(!canStart()||!hasWindowFocus()||actionDialog!=null)return;
        if(p.confirmation){
            AlertDialog dialog=dialogBuilder().setTitle(p.name)
                .setMessage(getString(confirmationMessage(action),p.name)).setNegativeButton(R.string.cancel,null)
                .setPositiveButton(actionLabel(action),(d,w)->authorize(p,action)).create();
            actionDialog=dialog;dialog.setOnDismissListener(d->{if(actionDialog==dialog)actionDialog=null;});
            dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
        }else authorize(p,action);
    }
    private void authorize(DoorProfile p,DoorAction action){
        if(!canStart())return;
        if(!p.biometric){sendAction(p,action);return;}
        int allowed=BiometricManager.Authenticators.BIOMETRIC_STRONG|BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        BiometricManager manager=getSystemService(BiometricManager.class);
        if(manager==null||manager.canAuthenticate(allowed)!=BiometricManager.BIOMETRIC_SUCCESS){toast(R.string.auth_unavailable);return;}
        busy=true;int g=++generation;render();
        CancellationSignal signal=new CancellationSignal();biometricCancel=signal;
        try{
            new BiometricPrompt.Builder(this).setTitle(getString(R.string.confirm_action,p.name,getString(actionLabel(action))))
                .setSubtitle(getString(R.string.auth_required)).setAllowedAuthenticators(allowed).build()
                .authenticate(signal,getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){
                        if(g!=generation||biometricCancel!=signal)return;
                        biometricCancel=null;busy=false;
                        if(!visible||!resumed||deviceLocked()){setActionStatus(getString(R.string.action_cancelled),ActionFeedback.Kind.WARNING);render();return;}
                        sendAction(p,action);
                    }
                    @Override public void onAuthenticationError(int code,CharSequence err){
                        if(g!=generation||biometricCancel!=signal)return;
                        biometricCancel=null;busy=false;setActionStatus(getString(R.string.action_cancelled),ActionFeedback.Kind.WARNING);render();
                    }
                });
        }catch(RuntimeException e){biometricCancel=null;busy=false;toast(R.string.auth_unavailable);render();}
    }
    private void sendAction(DoorProfile p,DoorAction action){
        if(!canStart()){render();return;}
        if(!COMMAND_RUNNING.compareAndSet(false,true)){toast(R.string.command_blocked);render();return;}
        // Capture the exact authorized profile and credentials, never a later selection.
        final HaCredentials creds=session.credentials;
        final int g=++generation;
        stopLive();widgetSnapshot(false,null);commandPending=true;busy=true;setActionStatus(getString(R.string.action_running),ActionFeedback.Kind.PENDING);render();
        try{
            worker.execute(()->{
                String message;boolean acknowledged=false;
                try{
                    HaCommandClient.execute(creds,p,action,()->g==generation&&visible&&resumed&&!deviceLocked());
                    message=getString(acknowledgementMessage(action));acknowledged=true;
                }catch(HaCommandClient.Problem e){log(DiagnosticHistory.Code.COMMAND_ERROR);message=commandError(e);}
                catch(RuntimeException e){log(DiagnosticHistory.Code.COMMAND_ERROR);message=getString(R.string.action_uncertain);}
                finally{LAST_COMMAND.set(SystemClock.elapsedRealtime());COMMAND_RUNNING.set(false);}
                final String result=message;final boolean wasAcknowledged=acknowledged;
                runOnUiThread(()->{
                    if(g!=generation||!visible||isFinishing()||isDestroyed())return;
                    commandPending=false;busy=false;entities=Collections.emptyList();connectionStatus=getString(R.string.refresh_after_command);
                    setActionStatus(result,wasAcknowledged?ActionFeedback.Kind.ACKNOWLEDGED:ActionFeedback.Kind.WARNING);render();if(resumed)refresh();
                });
            });
        }catch(RejectedExecutionException e){COMMAND_RUNNING.set(false);commandPending=false;busy=false;setActionStatus(getString(R.string.action_cancelled),ActionFeedback.Kind.WARNING);render();}
    }
    private int acknowledgementMessage(DoorAction action){
        switch(action){
            case PRESS:case PRESS_HELPER:case OPEN_LOCK:case OPEN_COVER:return R.string.action_open_sent;
            case UNLOCK:return R.string.action_unlock_sent;
            case LOCK:return R.string.action_lock_sent;
            case CLOSE_COVER:return R.string.action_close_sent;
            case STOP_COVER:return R.string.action_stop_sent;
            case SWITCH_ON:return R.string.action_switch_sent;
            case SCRIPT_RUN:return R.string.action_script_sent;
            default:return R.string.action_sent;
        }
    }
    private String commandError(HaCommandClient.Problem e){
        switch(e.failure){
            case CANCELLED:return getString(R.string.action_cancelled);
            case UNAVAILABLE:return getString(R.string.action_unavailable);
            case UNSUPPORTED:return getString(R.string.action_unsupported);
            case AUTH:return getString(R.string.auth_error);
            case TLS:return getString(R.string.tls_error);
            case REDIRECT:return getString(R.string.redirect_error);
            case NETWORK:return getString(R.string.connection_error);
            default:return getString(R.string.action_uncertain);
        }
    }
    private String failure(HaReadClient.Problem p){
        log(DiagnosticHistory.Code.valueOf("READ_"+p.failure.name()));
        switch(p.failure){case AUTH:return getString(R.string.auth_error);case TLS:return getString(R.string.tls_error);case REDIRECT:return getString(R.string.redirect_error);case RESPONSE:return getString(R.string.response_error);case TOO_LARGE:return getString(R.string.large_error);default:return getString(R.string.connection_error);}
    }
    private void showRefreshIndicator(float fraction){
        refreshIndicator.setAlpha(Math.max(0.35f,fraction));
        refreshIndicator.setTranslationY(dp(12)*fraction);
        refreshIndicator.setVisibility(android.view.View.VISIBLE);
    }
    private void hideRefreshIndicator(){
        if(refreshIndicator!=null)refreshIndicator.setVisibility(android.view.View.GONE);
    }
    private void refresh(){
        if(session==null||busy||!visible||isFinishing()||isDestroyed()||worker.isShutdown()||connectionForm!=null){if(!refreshing)hideRefreshIndicator();return;}
        stopLive();liveNeedsRefresh=false;final HaCredentials creds=session.credentials;int g=++generation;
        busy=true;refreshing=true;long started=SystemClock.elapsedRealtime();
        // Keep the last snapshot visible, clearly marked as being refreshed; actions are disabled.
        connectionStatus=getString(R.string.refreshing);showRefreshIndicator(1f);render();
        worker.execute(()->{
            if(g!=generation)return;
            List<HaEntity> result;String message;
            try{result=HaReadClient.snapshot(creds);message=getString(R.string.connected,DateFormat.getTimeInstance().format(new Date()));}
            catch(HaReadClient.Problem e){result=Collections.emptyList();message=failure(e);}
            final List<HaEntity> data=result;final String status=message;
            runOnUiThread(()->{
                if(g!=generation||!visible||isFinishing()||isDestroyed())return;
                // Make quick responses perceptible without sending additional requests.
                refreshIndicator.postDelayed(()->{
                    if(g!=generation||!visible||isFinishing()||isDestroyed())return;
                    busy=false;refreshing=false;entities=data;connectionStatus=status;widgetSnapshot(!data.isEmpty(),null);hideRefreshIndicator();render();startLive();
                },Math.max(0,400-(SystemClock.elapsedRealtime()-started)));
            });
        });
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(scroll!=null){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    pull.start(e.getRawX(),e.getRawY(),page==Page.HOME&&session!=null&&!busy&&connectionForm==null&&actionDialog==null&&scroll.getScrollY()==0);break;
                case MotionEvent.ACTION_MOVE:
                    boolean wasPulling=pull.active();
                    if(pull.move(e.getRawX(),e.getRawY(),scroll.getScrollY()==0&&!busy)){
                        if(!wasPulling){
                            MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                        }
                        showRefreshIndicator(pull.fraction());return true;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if(pull.active()){
                        boolean trigger=pull.release(e.getRawY());
                        if(trigger)refresh();else hideRefreshIndicator();
                        return true;
                    }
                    pull.cancel();break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_CANCEL:
                    boolean intercepted=pull.active();pull.cancel();if(!refreshing)hideRefreshIndicator();
                    if(intercepted)return true;break;
            }
        }return super.dispatchTouchEvent(e);
    }
    private LinearLayout form(){LinearLayout l=column();l.setPadding(dp(20),dp(12),dp(20),dp(16));return l;}
    private void fieldLabel(LinearLayout l,int label){fieldLabel(l,label,false);}
    private void fieldLabel(LinearLayout l,int label,boolean required){
        if(l.getChildCount()>0)gap(l,10);l.addView(text(required?getString(R.string.required_field_label,getString(label)):getString(label),14,FG,true));gap(l,4);
    }
    private void requiredLegend(LinearLayout l){
        gap(l,8);l.addView(text(getString(R.string.required_fields_legend),12,MUTED,false));
    }
    private void sensorHelp(LinearLayout l){
        Button help=new Button(this,null,android.R.attr.borderlessButtonStyle);
        help.setText(R.string.sensor_help_title);help.setTextColor(MUTED);help.setAllCaps(false);
        help.setTextSize(13);help.setMinHeight(dp(48));help.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        help.setOnClickListener(v->dialogBuilder().setTitle(R.string.sensor_help_title)
            .setMessage(R.string.sensor_help_body).setPositiveButton(android.R.string.ok,null).show());
        l.addView(help,new LinearLayout.LayoutParams(-1,-2));
    }
    private ScrollView wrap(LinearLayout l){ScrollView s=new ScrollView(this);s.addView(l);return s;}
    private void connectionDialog(){connectionDialog(false);}
    private void connectionDialog(boolean adding){
        if(busy||connectionForm!=null)return;
        if(session==null&&SecureStore.exists(this)){
            dialogBuilder().setMessage(R.string.storage_error).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.forget,(d,w)->forgetDialog()).show();return;
        }
        final boolean newConnection=session==null||adding;
        LinearLayout l=form();fieldLabel(l,R.string.server_name);
        EditText instanceName=new EditText(this);instanceName.setSingleLine(true);instanceName.setHint(R.string.server_name_hint);if(!newConnection)instanceName.setText(session.name);l.addView(instanceName);
        fieldLabel(l,R.string.origin,newConnection);
        EditText url=new EditText(this);url.setSingleLine(true);url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);url.setHint("https://homeassistant.example");l.addView(url);
        fieldLabel(l,R.string.token,newConnection);EditText token=new EditText(this);token.setSingleLine(true);token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        token.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);token.setImportantForContentCapture(android.view.View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);token.setSaveEnabled(false);l.addView(token);
        if(session!=null&&!adding){url.setText(session.credentials.origin);url.setEnabled(false);token.setHint(R.string.token_hint);}
        gap(l,6);
        Button createToken=btn(getString(R.string.create_token),false);l.addView(createToken);
        l.addView(text(getString(R.string.token_help),13,MUTED,false));gap(l,8);
        l.addView(text(getString(R.string.privacy_note),13,MUTED,false));l.addView(text(getString(R.string.change_server),13,WARN,false));
        if(newConnection)requiredLegend(l);
        TextView feedback=text("",14,WARN,false);l.addView(feedback);
        AlertDialog.Builder builder=dialogBuilder().setTitle(R.string.connection).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.check_connection,null);
        final boolean[] forgetting={false};
        if(!adding&&session!=null)builder.setNeutralButton(R.string.forget,(d,w)->{forgetting[0]=true;forgetDialog();});
        AlertDialog dialog=builder.create();stopLive();connectionForm=dialog;
        dialog.setOnDismissListener(d->{
            if(connectionForm==dialog)connectionForm=null;
            if(!forgetting[0]&&visible&&resumed&&session!=null&&!busy){if(connectionStatus.isEmpty())refresh();else startLive();}
        });
        createToken.setOnClickListener(v->{
            if(busy)return;
            final String address;
            try{address=HaCredentials.securityPage(url.getText().toString());}
            catch(IllegalArgumentException err){feedback.setText(R.string.invalid_token_address);return;}
            try{
                android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(address));
                intent.addCategory(android.content.Intent.CATEGORY_BROWSABLE);
                // Only the validated origin and fixed path; never include the token or extras.
                startActivity(intent);feedback.setText("");
            }catch(android.content.ActivityNotFoundException|SecurityException err){feedback.setText(R.string.token_browser_unavailable);}
        });
        // Protect the credential dialog before its first visible frame.
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(busy)return;
            final HaCredentials newCreds;
            try{
                String address=url.getText().toString().trim(),value=token.getText().toString().trim();
                if(value.isEmpty()&&session!=null&&!adding){
                    HaCredentials candidate=new HaCredentials(address,session.credentials.token);
                    if(!candidate.origin.equals(session.credentials.origin))throw new IllegalArgumentException();
                    newCreds=candidate;
                }else newCreds=new HaCredentials(address,value);
            }catch(IllegalArgumentException err){feedback.setText(R.string.invalid_connection);return;}
            final String instanceLabel;
            try{instanceLabel=ServerProfiles.validateName(instanceName.getText().toString());}catch(IllegalArgumentException ex){instanceName.setError(getString(R.string.server_name_invalid));return;}
            final ServerProfiles next;
            try{next=session==null?new ServerProfiles(newCreds,new DoorList()).withName(instanceLabel):adding?session.add(newCreds,instanceLabel):session.withCredentials(newCreds).withName(instanceLabel);}
            catch(IllegalArgumentException ex){feedback.setText(R.string.duplicate_server);return;}
            stopLive();
            int g=++generation;busy=true;dialog.setCancelable(false);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);if(dialog.getButton(AlertDialog.BUTTON_NEUTRAL)!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
            feedback.setText(R.string.checking);createToken.setEnabled(false);
            worker.execute(()->{
                if(g!=generation){runOnUiThread(dialog::dismiss);return;}
                List<HaEntity> found;String error=null;
                try{found=HaReadClient.snapshot(newCreds);}catch(HaReadClient.Problem e){found=Collections.emptyList();error=failure(e);}
                final List<HaEntity> data=found;final String fail=error;
                runOnUiThread(()->{
                    if(g!=generation||!visible||isFinishing()||isDestroyed()){dialog.dismiss();return;}
                    busy=false;String msg=fail;
                    if(msg==null)try{SecureStore.save(this,next);session=next;}catch(Exception e){log(DiagnosticHistory.Code.STORAGE_ERROR);msg=getString(R.string.storage_error);}
                    if(msg!=null){feedback.setText(msg);createToken.setEnabled(true);dialog.setCancelable(true);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);if(dialog.getButton(AlertDialog.BUTTON_NEUTRAL)!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);return;}
                    token.setText("");entities=data;connectionStatus=getString(R.string.connected,DateFormat.getTimeInstance().format(new Date()));catalogChanged();widgetSnapshot(true,null);dialog.dismiss();render();startLive();
                });
            });
        });
    }
    private void forgetDialog(){dialogBuilder().setMessage(R.string.forget_question).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.forget,(d,w)->{
        try{ServerProfiles next=session==null?null:session.removeActive();if(next==null)SecureStore.clear(this);else SecureStore.save(this,next);session=next;catalogChanged();resetConnectionView();if(session!=null)refresh();}catch(Exception e){log(DiagnosticHistory.Code.STORAGE_ERROR);toast(R.string.storage_error);}
    }).show();}
    private final class EntityPicker{
        String id;String domain;final Button button;final boolean optional;Runnable onSelection=()->{};
        java.util.function.Supplier<String> anchor=()->"";EntitySuggestion.Role role;
        boolean suggested(HaEntity e){return role!=null&&EntitySuggestion.likely(anchor.get(),e,role);}
        EntityPicker(LinearLayout l,int title,String domain,String id,boolean optional){
            this.domain=domain;this.id=id;this.optional=optional;fieldLabel(l,title,!optional);button=btn("",false);l.addView(button);update();button.setOnClickListener(v->choose());
        }
        void update(){HaEntity e=entity(id);button.setText(id.isEmpty()?getString(optional?R.string.not_selected:R.string.select_entity):e==null?id:e.name+"\n"+e.id);}
        void setDomain(String d){if(!domain.equals(d)){domain=d;if(!HaEntity.validId(id,d))id="";update();}}
        void choose(){
            List<HaEntity> matches=new ArrayList<>();for(HaEntity e:entities)if(e.is(domain)&&(!"sensor".equals(domain)||e.percentageSensor()))matches.add(e);
            matches.sort(java.util.Comparator.comparing((HaEntity e)->!suggested(e)).thenComparing(e->e.name,String.CASE_INSENSITIVE_ORDER).thenComparing(e->e.id));
            if(matches.isEmpty()&&!optional){toast(R.string.no_entities);return;}
            LinearLayout l=form();EditText query=new EditText(MainActivity.this);query.setSingleLine(true);query.setHint(R.string.search_entity);l.addView(query);
            ListView rows=new ListView(MainActivity.this);rows.setDividerHeight(dp(1));l.addView(rows,new LinearLayout.LayoutParams(-1,dp(310)));
            ArrayList<HaEntity> displayed=new ArrayList<>();
            Runnable filter=()->{
                displayed.clear();ArrayList<String> labels=new ArrayList<>();
                String q=query.getText().toString().toLowerCase(Locale.ROOT);
                if(optional){displayed.add(null);labels.add(getString(R.string.not_selected));}
                for(HaEntity e:matches)if((e.name+" "+e.id).toLowerCase(Locale.ROOT).contains(q)){displayed.add(e);labels.add((suggested(e)?getString(R.string.suggested_entity)+" · ":"")+e.name+"\n"+e.id);}
                rows.setAdapter(new ArrayAdapter<>(MainActivity.this,android.R.layout.simple_list_item_1,labels));
            };
            query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int before,int count){filter.run();}public void afterTextChanged(Editable e){}});
            filter.run();AlertDialog dlg=dialogBuilder().setTitle(R.string.select_entity).setView(l).setNegativeButton(R.string.cancel,null).create();dlg.show();
            rows.setOnItemClickListener((parent,v,pos,rowId)->{if(pos<0||pos>=displayed.size())return;HaEntity e=displayed.get(pos);id=e==null?"":e.id;update();onSelection.run();dlg.dismiss();});
        }
    }
    private void editor(DoorProfile existing){
        if(page!=Page.MANAGE||busy||session==null)return;
        if(existing==null&&entities.isEmpty()){toast(R.string.no_entities);return;}
        LinearLayout l=form();fieldLabel(l,R.string.name,true);EditText name=new EditText(this);name.setSingleLine(true);if(existing!=null)name.setText(existing.name);l.addView(name);
        fieldLabel(l,R.string.type,true);Spinner types=new Spinner(this);types.setMinimumHeight(dp(48));DoorProfile.Type[] values=DoorProfile.Type.values();String[] labels=new String[values.length];for(int i=0;i<values.length;i++)labels[i]=getString(label(values[i]));
        types.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));if(existing!=null)types.setSelection(existing.type.ordinal());l.addView(types);
        fieldLabel(l,R.string.icon);Spinner icons=new Spinner(this);icons.setMinimumHeight(dp(48));DoorProfile.Icon[] iconValues=DoorProfile.Icon.values();
        String[] iconNames=getResources().getStringArray(R.array.access_icons);
        ArrayAdapter<String> iconAdapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,iconNames){
            private android.view.View iconRow(int pos){
                LinearLayout row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(8),dp(8),dp(12),dp(8));row.setMinimumHeight(dp(48));
                int selected=Math.max(0,types.getSelectedItemPosition());
                ImageView image=new ImageView(MainActivity.this);image.setImageResource(iconFor(iconValues[pos],values[selected]));image.setBackground(shape(0xff14392f,10));image.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(image,new LinearLayout.LayoutParams(dp(36),dp(36)));
                TextView label=text(getItem(pos),16,FG,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(12);row.addView(label,lp);return row;
            }
            @Override public android.view.View getView(int pos,android.view.View convert,android.view.ViewGroup parent){return iconRow(pos);}
            @Override public android.view.View getDropDownView(int pos,android.view.View convert,android.view.ViewGroup parent){return iconRow(pos);}
        };
        icons.setAdapter(iconAdapter);icons.setSelection(existing==null?0:existing.icon.ordinal());l.addView(icons);
        if(existing!=null){Button shortcut=btn(getString(R.string.shortcut),false);l.addView(shortcut);shortcut.setOnClickListener(v->pinShortcut(existing));}
        DoorProfile.Type initial=existing==null?values[0]:existing.type;
        final EntityPicker main=new EntityPicker(l,R.string.entity,initial.domain(),existing==null?"":existing.entity,false);
        final EntityPicker contact=new EntityPicker(l,R.string.contact,"binary_sensor",existing==null?"":existing.contactEntity,true);
        final CheckBox invertContact=new CheckBox(this);invertContact.setText(R.string.invert_contact);invertContact.setChecked(existing!=null&&existing.contactInverted);l.addView(invertContact);
        contact.onSelection=()->invertContact.setVisibility(contact.id.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);contact.onSelection.run();
        final EntityPicker lock=new EntityPicker(l,R.string.lock_sensor,"lock",existing==null?"":existing.lockEntity,true);
        final EntityPicker availability=new EntityPicker(l,R.string.availability_sensor,"binary_sensor",existing==null?"":existing.availabilityEntity,true);
        final CheckBox invertAvailability=new CheckBox(this);invertAvailability.setText(R.string.invert_availability);invertAvailability.setChecked(existing!=null&&existing.availabilityInverted);l.addView(invertAvailability);
        availability.onSelection=()->invertAvailability.setVisibility(availability.id.isEmpty()?android.view.View.GONE:android.view.View.VISIBLE);availability.onSelection.run();
        final EntityPicker battery=new EntityPicker(l,R.string.battery_sensor,"sensor",existing==null?"":existing.batteryEntity,true);
        contact.anchor=()->main.id;contact.role=EntitySuggestion.Role.CONTACT;
        lock.anchor=()->main.id;lock.role=EntitySuggestion.Role.LOCK;
        availability.anchor=()->main.id;availability.role=EntitySuggestion.Role.AVAILABILITY;
        battery.anchor=()->main.id;battery.role=EntitySuggestion.Role.BATTERY;
        sensorHelp(l);
        CheckBox confirm=new CheckBox(this);confirm.setText(R.string.confirm);confirm.setChecked(existing==null||existing.confirmation);l.addView(confirm);
        CheckBox bio=new CheckBox(this);bio.setText(R.string.bio);bio.setChecked(existing!=null&&existing.biometric);l.addView(bio);
        TextView relayWarning=text(getString(R.string.relay_warning),12,WARN,false),scriptWarning=text(getString(R.string.script_warning),12,WARN,false);
        l.addView(relayWarning);l.addView(scriptWarning);
        TextView helperWarning=text(getString(R.string.input_button_warning),12,WARN,false);l.addView(helperWarning);
        java.util.function.Consumer<DoorProfile.Type> warnings=type->{
            relayWarning.setVisibility(type==DoorProfile.Type.SWITCH?android.view.View.VISIBLE:android.view.View.GONE);
            scriptWarning.setVisibility(type==DoorProfile.Type.SCRIPT?android.view.View.VISIBLE:android.view.View.GONE);
            helperWarning.setVisibility(type==DoorProfile.Type.INPUT_BUTTON?android.view.View.VISIBLE:android.view.View.GONE);
        };
        warnings.accept(initial);
        types.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int pos,long id){
                if(pos>=0&&pos<values.length){main.setDomain(values[pos].domain());warnings.accept(values[pos]);iconAdapter.notifyDataSetChanged();}
            }
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
        requiredLegend(l);
        TextView error=text("",13,WARN,false);l.addView(error);
        AlertDialog.Builder b=dialogBuilder().setTitle(existing==null?R.string.add:R.string.edit).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,null);
        if(existing!=null)b.setNeutralButton(R.string.remove,(d,w)->dialogBuilder().setMessage(R.string.delete_live_question).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.remove,(dd,ww)->{if(session==null)return;DoorList list=copy(current());list.remove(existing.id);if(commitDoors(list))render();}).show());
        AlertDialog dialog=b.create();dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(session==null){dialog.dismiss();return;}
            String n=name.getText().toString();DoorProfile.Type type=values[types.getSelectedItemPosition()];
            if(n.trim().isEmpty()||n.trim().length()>80){name.setError(getString(R.string.invalid));return;}
            if(!HaEntity.validId(main.id,type.domain())){error.setText(R.string.select_required);return;}
            try{
                DoorProfile p=DoorProfile.live(existing==null?null:existing.id,n,type,confirm.isChecked(),bio.isChecked(),main.id,contact.id,lock.id,availability.id,iconValues[icons.getSelectedItemPosition()],invertContact.isChecked(),invertAvailability.isChecked(),battery.id);
                DoorList list=copy(current());if(existing==null)list.add(p);else list.update(p);if(commitDoors(list)){render();dialog.dismiss();}
            }catch(IllegalArgumentException e){error.setText(R.string.select_required);}
        });
    }
}
