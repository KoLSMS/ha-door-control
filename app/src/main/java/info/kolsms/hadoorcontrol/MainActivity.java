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
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
import java.text.DateFormat;

/** Demo and live mode use distinct stores. Only foreground, explicitly authorized actions can write. */
public final class MainActivity extends Activity {
    private static final int BG=0xff101d24,CARD=0xff1a2c34,FG=0xffeff8f5,MUTED=0xffaec2c5,GREEN=0xff70e3bd,WARN=0xffffd09b;
    private DoorList demoDoors=new DoorList();
    private SecureStore.Session session;
    private boolean live,busy,pulling,demoLoaded;
    private volatile boolean visible,resumed,commandPending;
    private CancellationSignal biometricCancel;
    private AlertDialog actionDialog,connectionForm;
    private static final AtomicBoolean COMMAND_RUNNING=new AtomicBoolean(false);
    private static final AtomicLong LAST_COMMAND=new AtomicLong(-10000L);
    private String actionStatus="";
    private float downX,downY;
    private volatile int generation;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private List<HaEntity> entities=Collections.emptyList();
    private String connectionStatus="";
    private LinearLayout content;
    private ScrollView scroll;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        // Main views are intentionally screenshot-friendly; credentials are protected separately.
        if(SecureStore.exists(this))try{session=SecureStore.load(this);}catch(Exception e){connectionStatus=getString(R.string.storage_error);}
        // Old previews defaulted to demo; only the new explicit preference opts in.
        live=!getPreferences(MODE_PRIVATE).getBoolean("demo_selected",false);
        if(!live)restoreDemo();
        scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        content=column();scroll.addView(content);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets in=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            content.setPadding(dp(20)+in.left,dp(22)+in.top,dp(20)+in.right,dp(22)+in.bottom);return i;
        });
        render();
    }
    @Override protected void onStart(){super.onStart();visible=true;if(live&&connectionForm==null)refresh();}
    @Override protected void onResume(){super.onResume();resumed=true;if(content!=null)render();}
    @Override protected void onPause(){
        resumed=false;
        if(actionDialog!=null){actionDialog.dismiss();actionDialog=null;}
        if(commandPending){generation++;commandPending=false;busy=false;actionStatus=getString(R.string.action_uncertain);}
        super.onPause();
    }
    @Override protected void onStop(){
        visible=false;generation++;busy=false;
        if(biometricCancel!=null){biometricCancel.cancel();biometricCancel=null;}
        entities=Collections.emptyList();connectionStatus="";super.onStop();
    }
    @Override protected void onDestroy(){worker.shutdown();super.onDestroy();}
    private void restoreDemo(){
        if(demoLoaded)return;
        demoLoaded=true;
        String saved=getPreferences(MODE_PRIVATE).getString("demo_profiles",null);
        if(saved==null){
            demoDoors.add(DoorProfile.create(getString(R.string.front_door),DoorProfile.Type.BUTTON,true,false));
            demoDoors.add(DoorProfile.create(getString(R.string.apartment_door),DoorProfile.Type.LOCK,true,false));
            demoDoors.add(DoorProfile.create(getString(R.string.garage),DoorProfile.Type.COVER,true,false));return;
        }
        try{
            DoorList loaded=new DoorList();JSONArray a=new JSONArray(saved);
            for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);
                loaded.add(new DoorProfile(o.getString("id"),o.getString("name"),DoorProfile.Type.valueOf(o.getString("type")),o.getBoolean("confirm"),o.getBoolean("biometric")));
            }demoDoors=loaded;
        }catch(JSONException|IllegalArgumentException ex){demoDoors=new DoorList();}
    }
    private void persistDemo(){
        JSONArray a=new JSONArray();
        try{for(DoorProfile p:demoDoors.all())a.put(new JSONObject().put("id",p.id).put("name",p.name).put("type",p.type.name()).put("confirm",p.confirmation).put("biometric",p.biometric));
            getPreferences(MODE_PRIVATE).edit().putString("demo_profiles",a.toString()).apply();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
    private DoorList copy(DoorList d){DoorList c=new DoorList();for(DoorProfile p:d.all())c.add(p);return c;}
    private AccessMode accessMode(){return AccessMode.resolve(!live,session!=null);}
    private DoorList current(){return accessMode().profiles(session==null?null:session.doors,demoDoors);}
    private boolean commitDoors(DoorList updated){
        if(!live){demoDoors=updated;persistDemo();return true;}
        if(session==null)return false;
        try{SecureStore.Session next=new SecureStore.Session(session.credentials,updated);SecureStore.save(this,next);session=next;return true;}
        catch(Exception e){toast(R.string.storage_error);return false;}
    }
    private void setMode(boolean mode){
        if(busy)return;actionStatus="";
        if(!mode)restoreDemo();
        generation++;busy=false;entities=Collections.emptyList();connectionStatus="";
        live=mode;getPreferences(MODE_PRIVATE).edit().putBoolean("demo_selected",!mode).apply();render();
        if(live)refresh();
    }
    private GradientDrawable shape(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private TextView text(String value,int sp,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void gap(LinearLayout l,int n){l.addView(new android.view.View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    private Button btn(String label,boolean primary){
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(primary?0xff12382e:FG);
        b.setBackground(shape(primary?GREEN:0xff30464c,12));b.setMinHeight(dp(48));return b;
    }
    private int label(DoorProfile.Type type){
        switch(type){case BUTTON:return R.string.button_type;case LOCK:return R.string.lock_type;case SWITCH:return R.string.switch_type;case SCRIPT:return R.string.script_type;default:return R.string.cover_type;}
    }
    private void toast(int id){Toast.makeText(this,id,Toast.LENGTH_LONG).show();}
    private void render(){
        content.removeAllViews();
        content.addView(text(getString(R.string.app_name),30,FG,true));gap(content,8);
        if(accessMode()==AccessMode.UNCONFIGURED){renderUnconfigured();return;}
        content.addView(text(getString(live?R.string.live_mode:R.string.demo),14,live?WARN:GREEN,true));
        if(live){
            gap(content,8);content.addView(text(connectionStatus.isEmpty()?getString(R.string.not_connected):connectionStatus,14,MUTED,false));
            gap(content,8);Button refresh=btn(getString(R.string.refresh),false);refresh.setEnabled(!busy);refresh.setOnClickListener(v->refresh());content.addView(refresh);
        } else if(!connectionStatus.isEmpty()){gap(content,6);content.addView(text(connectionStatus,13,WARN,false));}
        gap(content,8);
        LinearLayout modes=new LinearLayout(this);
        Button mode=btn(getString(live?R.string.demo_mode:R.string.live),false);mode.setEnabled(!busy);mode.setOnClickListener(v->setMode(!live));modes.addView(mode,new LinearLayout.LayoutParams(0,-2,1));
        Button setup=btn(getString(R.string.connection),false);setup.setEnabled(!busy);setup.setOnClickListener(v->connectionDialog());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(8);modes.addView(setup,lp);content.addView(modes);
        if(live&&!actionStatus.isEmpty()){gap(content,10);content.addView(text(actionStatus,14,WARN,true));}
        gap(content,22);content.addView(text(getString(R.string.my_doors),22,FG,true));gap(content,12);
        List<DoorProfile> list=current().all();
        if(list.isEmpty()){content.addView(emptyCard(live?R.string.empty_live:R.string.empty));gap(content,12);}
        for(int i=0;i<list.size();i++){
            DoorProfile p=list.get(i);LinearLayout card=column();card.setPadding(dp(16),dp(16),dp(16),dp(16));card.setBackground(shape(CARD,20));
            LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);
            ImageView image=new ImageView(this);image.setImageResource(p.type==DoorProfile.Type.LOCK?R.drawable.apartment:R.drawable.door);image.setBackground(shape(0xff14392f,14));head.addView(image,new LinearLayout.LayoutParams(dp(54),dp(54)));
            LinearLayout titles=column();LinearLayout.LayoutParams tl=new LinearLayout.LayoutParams(0,-2,1);tl.leftMargin=dp(12);
            titles.addView(text(p.name,21,FG,true));titles.addView(text(getString(label(p.type)),14,MUTED,false));head.addView(titles,tl);card.addView(head);gap(card,10);
            if(live){renderStates(card,p);gap(card,12);renderActions(card,p);}
            else{card.addView(text(getString(R.string.status_demo),12,MUTED,false));
                String state=p.type==DoorProfile.Type.LOCK?getString(R.string.closed)+" · "+getString(R.string.locked):p.type==DoorProfile.Type.COVER?getString(R.string.closed):getString(R.string.available);
                card.addView(text(state,15,GREEN,true));gap(card,12);
                Button open=btn(getString(R.string.open),true);open.setOnClickListener(v->simulate(p));card.addView(open);
            }
            gap(card,8);
            LinearLayout tools=new LinearLayout(this);
            Button edit=btn(getString(R.string.edit),false);edit.setEnabled(!busy);edit.setOnClickListener(v->editor(p));tools.addView(edit,new LinearLayout.LayoutParams(0,-2,1));
            Button up=btn("↑",false);up.setContentDescription(getString(R.string.move_up));up.setEnabled(i>0&&!busy);up.setOnClickListener(v->move(p.id,-1));
            Button down=btn("↓",false);down.setContentDescription(getString(R.string.move_down));down.setEnabled(i+1<list.size()&&!busy);down.setOnClickListener(v->move(p.id,1));
            for(Button b:new Button[]{up,down}){LinearLayout.LayoutParams k=new LinearLayout.LayoutParams(dp(48),-2);k.leftMargin=dp(6);tools.addView(b,k);}
            card.addView(tools);content.addView(card);gap(content,12);
        }
        Button add=btn("+ "+getString(R.string.add),true);add.setEnabled(!busy);add.setOnClickListener(v->editor(null));content.addView(add);
        if(live&&!list.isEmpty()){gap(content,10);content.addView(text(getString(R.string.read_only),13,WARN,false));}
        gap(content,18);content.addView(text(getString(R.string.version),12,MUTED,false));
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
        gap(content,12);Button demo=btn(getString(R.string.demo_mode),false);demo.setEnabled(!busy);demo.setOnClickListener(v->setMode(false));content.addView(demo);
        gap(content,18);content.addView(text(getString(R.string.version),12,MUTED,false));
    }
    private void move(String id,int d){DoorList list=copy(current());list.move(id,d);if(commitDoors(list))render();}
    private HaEntity entity(String id){for(HaEntity e:entities)if(e.id.equals(id))return e;return null;}
    private String status(String id,String kind){
        HaEntity e=entity(id);if(e==null)return getString(R.string.unknown);
        if("unavailable".equals(e.state))return getString(R.string.unavailable);
        if(e.unavailable())return getString(R.string.unknown);
        switch(kind){
            case "contact":return "on".equals(e.state)?getString(R.string.open_state):"off".equals(e.state)?getString(R.string.closed):getString(R.string.unknown);
            case "availability":return "on".equals(e.state)?getString(R.string.available):"off".equals(e.state)?getString(R.string.unavailable):getString(R.string.unknown);
            case "lock":switch(e.state){
                case "locked":return getString(R.string.locked);case "unlocked":return getString(R.string.unlocked);
                case "jammed":return getString(R.string.jammed);case "open":return getString(R.string.open_state);
                case "opening":return getString(R.string.opening);case "locking":return getString(R.string.locking);case "unlocking":return getString(R.string.unlocking);default:return getString(R.string.unknown);}
            case "cover":switch(e.state){case "open":return getString(R.string.open_state);case "closed":return getString(R.string.closed);case "opening":return getString(R.string.opening);case "closing":return getString(R.string.closing);default:return getString(R.string.unknown);}
            default:return getString(R.string.available);
        }
    }
    private void renderStates(LinearLayout card,DoorProfile p){
        card.addView(text(getString(R.string.entity)+": "+p.entity,12,MUTED,false));
        card.addView(text(getString(R.string.device_status)+": "+status(p.entity,"device"),14,FG,false));
        String lock=p.type==DoorProfile.Type.LOCK?p.entity:p.lockEntity;
        if(!lock.isEmpty())card.addView(text(getString(R.string.lock_sensor)+": "+status(lock,"lock"),14,FG,true));
        if(!p.contactEntity.isEmpty())card.addView(text(getString(R.string.contact)+": "+status(p.contactEntity,"contact"),14,FG,true));
        else if(p.type==DoorProfile.Type.COVER)card.addView(text(status(p.entity,"cover"),14,FG,true));
        if(!p.availabilityEntity.isEmpty())card.addView(text(getString(R.string.availability_sensor)+": "+status(p.availabilityEntity,"availability"),14,MUTED,false));
    }
    private int actionLabel(DoorAction action){
        switch(action){
            case PRESS:case OPEN_LOCK:case OPEN_COVER:return R.string.open_door;
            case UNLOCK:return R.string.unlock_action;case LOCK:return R.string.lock_action;
            case SWITCH_ON:return R.string.relay_on;case SCRIPT_RUN:return R.string.run_script;
            default:return R.string.close_cover;
        }
    }
    private void renderActions(LinearLayout card,DoorProfile p){
        DoorAction[] actions;
        switch(p.type){
            case BUTTON:actions=new DoorAction[]{DoorAction.PRESS};break;
            case LOCK:actions=new DoorAction[]{DoorAction.OPEN_LOCK,DoorAction.UNLOCK,DoorAction.LOCK};break;
            case SWITCH:actions=new DoorAction[]{DoorAction.SWITCH_ON};break;
            case SCRIPT:actions=new DoorAction[]{DoorAction.SCRIPT_RUN};break;
            default:actions=new DoorAction[]{DoorAction.OPEN_COVER,DoorAction.CLOSE_COVER};
        }
        HaEntity state=entity(p.entity);
        boolean first=true;
        for(DoorAction action:actions){
            if(action==DoorAction.OPEN_LOCK&&state!=null&&(state.features&1)==0){
                card.addView(text(getString(R.string.lock_open_unavailable),12,WARN,false));continue;
            }
            if((action==DoorAction.OPEN_COVER||action==DoorAction.CLOSE_COVER)&&state!=null&&!action.supports(state.state,state.features))continue;
            if(!first)gap(card,6);first=false;
            Button b=btn(getString(actionLabel(action)),action==DoorAction.PRESS||action==DoorAction.OPEN_LOCK||action==DoorAction.OPEN_COVER);
            b.setFilterTouchesWhenObscured(true);b.setEnabled(!busy&&!COMMAND_RUNNING.get());
            b.setContentDescription(p.name+" · "+getString(actionLabel(action)));
            b.setOnClickListener(v->chooseAction(p,action));card.addView(b);
        }
    }
    private boolean deviceLocked(){
        KeyguardManager k=getSystemService(KeyguardManager.class);
        return k==null||k.isDeviceLocked()||k.isKeyguardLocked();
    }
    private boolean canStart(){
        if(!live||session==null||busy||!visible||!resumed||isFinishing()||isDestroyed())return false;
        if(deviceLocked()){toast(R.string.unlock_phone);return false;}
        if(COMMAND_RUNNING.get()||SystemClock.elapsedRealtime()-LAST_COMMAND.get()<2500){toast(R.string.command_blocked);return false;}
        return true;
    }
    private void chooseAction(DoorProfile p,DoorAction action){
        if(!canStart()||!hasWindowFocus()||actionDialog!=null)return;
        if(p.confirmation){
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle(getString(R.string.confirm_action,p.name,getString(actionLabel(action))))
                .setMessage(R.string.confirm_real).setNegativeButton(R.string.cancel,null)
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
                        if(!visible||!resumed||deviceLocked()){actionStatus=getString(R.string.action_cancelled);render();return;}
                        sendAction(p,action);
                    }
                    @Override public void onAuthenticationError(int code,CharSequence err){
                        if(g!=generation||biometricCancel!=signal)return;
                        biometricCancel=null;busy=false;actionStatus=getString(R.string.action_cancelled);render();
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
        commandPending=true;busy=true;actionStatus=getString(R.string.action_running);render();
        try{
            worker.execute(()->{
                String message;
                try{
                    HaCommandClient.execute(creds,p,action,()->g==generation&&visible&&resumed&&!deviceLocked());
                    message=getString(R.string.action_sent);
                }catch(HaCommandClient.Problem e){message=commandError(e);}
                catch(RuntimeException e){message=getString(R.string.action_uncertain);}
                finally{LAST_COMMAND.set(SystemClock.elapsedRealtime());COMMAND_RUNNING.set(false);}
                final String result=message;
                runOnUiThread(()->{
                    if(g!=generation||!visible||isFinishing()||isDestroyed())return;
                    commandPending=false;busy=false;entities=Collections.emptyList();connectionStatus=getString(R.string.refresh_after_command);
                    actionStatus=result;render();
                });
            });
        }catch(RejectedExecutionException e){COMMAND_RUNNING.set(false);commandPending=false;busy=false;actionStatus=getString(R.string.action_cancelled);render();}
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
        switch(p.failure){case AUTH:return getString(R.string.auth_error);case TLS:return getString(R.string.tls_error);case REDIRECT:return getString(R.string.redirect_error);case RESPONSE:return getString(R.string.response_error);case TOO_LARGE:return getString(R.string.large_error);default:return getString(R.string.connection_error);}
    }
    private void refresh(){
        if(!live||session==null||busy||!visible)return;
        final HaCredentials creds=session.credentials;int g=++generation;busy=true;entities=Collections.emptyList();connectionStatus=getString(R.string.checking);render();
        worker.execute(()->{
            if(g!=generation)return;
            List<HaEntity> result;String message;
            try{result=HaReadClient.snapshot(creds);message=getString(R.string.connected,DateFormat.getTimeInstance().format(new Date()));}
            catch(HaReadClient.Problem e){result=Collections.emptyList();message=failure(e);}
            final List<HaEntity> data=result;final String status=message;
            runOnUiThread(()->{if(g!=generation||!visible||isFinishing()||isDestroyed())return;busy=false;entities=data;connectionStatus=status;render();});
        });
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(scroll!=null&&live){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:downY=e.getRawY();downX=e.getRawX();pulling=false;break;
                case MotionEvent.ACTION_MOVE:
                    if(!pulling&&scroll.getScrollY()==0&&e.getRawY()-downY>dp(64)&&Math.abs(e.getRawX()-downX)<dp(40)){
                        MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();pulling=true;
                    }if(pulling)return true;break;
                case MotionEvent.ACTION_UP:if(pulling){pulling=false;refresh();return true;}break;
                case MotionEvent.ACTION_CANCEL:pulling=false;break;
            }
        }return super.dispatchTouchEvent(e);
    }
    private LinearLayout form(){LinearLayout l=column();l.setPadding(dp(22),dp(12),dp(22),dp(12));return l;}
    private void fieldLabel(LinearLayout l,int label){l.addView(text(getString(label),14,FG,true));}
    private ScrollView wrap(LinearLayout l){ScrollView s=new ScrollView(this);s.addView(l);return s;}
    private void connectionDialog(){
        if(busy||connectionForm!=null)return;
        LinearLayout l=form();fieldLabel(l,R.string.origin);
        EditText url=new EditText(this);url.setSingleLine(true);url.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);url.setHint("https://homeassistant.example");l.addView(url);
        fieldLabel(l,R.string.token);EditText token=new EditText(this);token.setSingleLine(true);token.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        token.setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO);token.setImportantForContentCapture(android.view.View.IMPORTANT_FOR_CONTENT_CAPTURE_NO);token.setSaveEnabled(false);l.addView(token);
        if(session!=null){url.setText(session.credentials.origin);token.setHint(R.string.token_hint);}
        gap(l,6);
        Button createToken=btn(getString(R.string.create_token),false);l.addView(createToken);
        l.addView(text(getString(R.string.token_help),13,MUTED,false));gap(l,8);
        l.addView(text(getString(R.string.privacy_note),13,MUTED,false));l.addView(text(getString(R.string.change_server),13,WARN,false));
        TextView feedback=text("",14,WARN,false);l.addView(feedback);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle(R.string.connection).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.check_connection,null);
        final boolean[] forgetting={false};
        if(SecureStore.exists(this))builder.setNeutralButton(R.string.forget,(d,w)->{forgetting[0]=true;forgetDialog();});
        AlertDialog dialog=builder.create();connectionForm=dialog;
        dialog.setOnDismissListener(d->{
            if(connectionForm==dialog)connectionForm=null;
            if(!forgetting[0]&&visible&&resumed&&live&&session!=null&&connectionStatus.isEmpty()&&!busy)refresh();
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
            }catch(android.content.ActivityNotFoundException|SecurityException err){feedback.setText(R.string.browser_unavailable);}
        });
        // Protect the credential dialog before its first visible frame.
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(busy)return;
            final HaCredentials newCreds;
            try{
                String address=url.getText().toString().trim(),value=token.getText().toString().trim();
                if(value.isEmpty()&&session!=null){
                    HaCredentials candidate=new HaCredentials(address,session.credentials.token);
                    if(!candidate.origin.equals(session.credentials.origin))throw new IllegalArgumentException();
                    newCreds=candidate;
                }else newCreds=new HaCredentials(address,value);
            }catch(IllegalArgumentException err){feedback.setText(R.string.invalid_connection);return;}
            final DoorList list=session!=null&&session.credentials.origin.equals(newCreds.origin)?copy(session.doors):new DoorList();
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
                    if(msg==null)try{SecureStore.Session next=new SecureStore.Session(newCreds,list);SecureStore.save(this,next);session=next;}catch(Exception e){msg=getString(R.string.storage_error);}
                    if(msg!=null){feedback.setText(msg);createToken.setEnabled(true);dialog.setCancelable(true);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);if(dialog.getButton(AlertDialog.BUTTON_NEUTRAL)!=null)dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);return;}
                    token.setText("");live=true;entities=data;connectionStatus=getString(R.string.connected,DateFormat.getTimeInstance().format(new Date()));dialog.dismiss();getPreferences(MODE_PRIVATE).edit().putBoolean("demo_selected",false).apply();render();
                });
            });
        });
    }
    private void forgetDialog(){new AlertDialog.Builder(this).setMessage(R.string.forget_question).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.forget,(d,w)->{
        try{SecureStore.clear(this);session=null;setMode(true);}catch(Exception e){toast(R.string.storage_error);}
    }).show();}
    private void simulate(DoorProfile p){
        if(live)return;
        if(p.confirmation)new AlertDialog.Builder(this).setTitle(getString(R.string.opening_question,p.name)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.open,(d,w)->toast(R.string.done)).show();
        else toast(R.string.done);
    }
    private final class EntityPicker{
        String id;String domain;final Button button;final boolean optional;
        EntityPicker(LinearLayout l,int title,String domain,String id,boolean optional){
            this.domain=domain;this.id=id;this.optional=optional;fieldLabel(l,title);button=btn("",false);l.addView(button);update();button.setOnClickListener(v->choose());
        }
        void update(){HaEntity e=entity(id);button.setText(id.isEmpty()?getString(optional?R.string.not_selected:R.string.select_entity):e==null?id:e.name+"\n"+e.id);}
        void setDomain(String d){if(!domain.equals(d)){domain=d;if(!HaEntity.validId(id,d))id="";update();}}
        void choose(){
            List<HaEntity> matches=new ArrayList<>();for(HaEntity e:entities)if(e.is(domain))matches.add(e);
            if(matches.isEmpty()&&!optional){toast(R.string.no_entities);return;}
            LinearLayout l=form();EditText query=new EditText(MainActivity.this);query.setSingleLine(true);query.setHint(R.string.search_entity);l.addView(query);
            ListView rows=new ListView(MainActivity.this);rows.setDividerHeight(dp(1));l.addView(rows,new LinearLayout.LayoutParams(-1,dp(310)));
            ArrayList<HaEntity> displayed=new ArrayList<>();
            Runnable filter=()->{
                displayed.clear();ArrayList<String> labels=new ArrayList<>();
                String q=query.getText().toString().toLowerCase(Locale.ROOT);
                if(optional){displayed.add(null);labels.add(getString(R.string.not_selected));}
                for(HaEntity e:matches)if((e.name+" "+e.id).toLowerCase(Locale.ROOT).contains(q)){displayed.add(e);labels.add(e.name+"\n"+e.id);}
                rows.setAdapter(new ArrayAdapter<>(MainActivity.this,android.R.layout.simple_list_item_1,labels));
            };
            query.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int before,int count){filter.run();}public void afterTextChanged(Editable e){}});
            filter.run();AlertDialog dlg=new AlertDialog.Builder(MainActivity.this).setTitle(R.string.select_entity).setView(l).setNegativeButton(R.string.cancel,null).create();dlg.show();
            rows.setOnItemClickListener((parent,v,pos,rowId)->{HaEntity e=displayed.get(pos);id=e==null?"":e.id;update();dlg.dismiss();});
        }
    }
    private void editor(DoorProfile existing){
        if(busy)return;
        final boolean real=live;
        if(real&&session==null)return;
        if(real&&existing==null&&entities.isEmpty()){toast(R.string.no_entities);return;}
        LinearLayout l=form();fieldLabel(l,R.string.name);EditText name=new EditText(this);name.setSingleLine(true);if(existing!=null)name.setText(existing.name);l.addView(name);
        fieldLabel(l,R.string.type);Spinner types=new Spinner(this);DoorProfile.Type[] values=DoorProfile.Type.values();String[] labels=new String[values.length];for(int i=0;i<values.length;i++)labels[i]=getString(label(values[i]));
        types.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));if(existing!=null)types.setSelection(existing.type.ordinal());l.addView(types);
        DoorProfile.Type initial=existing==null?values[0]:existing.type;
        final EntityPicker main=real?new EntityPicker(l,R.string.entity,initial.domain(),existing==null?"":existing.entity,false):null;
        final EntityPicker contact=real?new EntityPicker(l,R.string.contact,"binary_sensor",existing==null?"":existing.contactEntity,true):null;
        final EntityPicker lock=real?new EntityPicker(l,R.string.lock_sensor,"lock",existing==null?"":existing.lockEntity,true):null;
        final EntityPicker availability=real?new EntityPicker(l,R.string.availability_sensor,"binary_sensor",existing==null?"":existing.availabilityEntity,true):null;
        if(real)types.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int pos,long id){main.setDomain(values[pos].domain());}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        CheckBox confirm=new CheckBox(this);confirm.setText(R.string.confirm);confirm.setChecked(existing==null||existing.confirmation);l.addView(confirm);
        CheckBox bio=new CheckBox(this);bio.setText(R.string.bio);bio.setChecked(existing!=null&&existing.biometric);bio.setEnabled(real);l.addView(bio);
        if(real){l.addView(text(getString(R.string.relay_warning),12,WARN,false));l.addView(text(getString(R.string.script_warning),12,WARN,false));}
        TextView error=text("",13,WARN,false);l.addView(error);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(existing==null?R.string.add:R.string.edit).setView(wrap(l)).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,null);
        if(existing!=null)b.setNeutralButton(R.string.remove,(d,w)->new AlertDialog.Builder(this).setMessage(real?R.string.delete_live_question:R.string.delete_question).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.remove,(dd,ww)->{if(live!=real)return;DoorList list=copy(current());list.remove(existing.id);if(commitDoors(list))render();}).show());
        AlertDialog dialog=b.create();dialog.show();dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(live!=real){dialog.dismiss();return;}
            String n=name.getText().toString();DoorProfile.Type type=values[types.getSelectedItemPosition()];
            if(n.trim().isEmpty()||n.trim().length()>80){name.setError(getString(R.string.invalid));return;}
            if(real&&!HaEntity.validId(main.id,type.domain())){error.setText(R.string.select_required);return;}
            try{
                DoorProfile p=real?DoorProfile.live(existing==null?null:existing.id,n,type,confirm.isChecked(),bio.isChecked(),main.id,contact.id,lock.id,availability.id):
                    existing==null?DoorProfile.create(n,type,confirm.isChecked(),false):existing.edit(n,type,confirm.isChecked(),false);
                DoorList list=copy(current());if(existing==null)list.add(p);else list.update(p);if(commitDoors(list)){render();dialog.dismiss();}
            }catch(IllegalArgumentException e){error.setText(R.string.select_required);}
        });
    }
}
