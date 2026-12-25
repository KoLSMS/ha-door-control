package info.kolsms.hadoorcontrol;

public final class DoorListTest {
    private static void check(boolean c){if(!c)throw new AssertionError();}
    public static void main(String[] args) throws Exception {
        check(AccessStatus.contact(new HaEntity("binary_sensor.test","","on"),true)==AccessStatus.CLOSED);
        check(AccessStatus.contact(new HaEntity("binary_sensor.test","","off"),true)==AccessStatus.OPEN);
        check(AccessStatus.availability(new HaEntity("binary_sensor.test","","off"),true)==AccessStatus.AVAILABLE);
        check(AccessStatus.availability(new HaEntity("binary_sensor.test","","on"),true)==AccessStatus.UNAVAILABLE);
        check(AccessStatus.contact(new HaEntity("binary_sensor.test","","unavailable"),true)==AccessStatus.UNAVAILABLE);
        check(AccessStatus.availability(new HaEntity("binary_sensor.test","","unknown"),true)==AccessStatus.UNKNOWN);
        check(AccessStatus.contact(null,true)==AccessStatus.UNKNOWN);
        check(AccessStatus.availabilityReported("off",true)==AccessStatus.AVAILABLE);
        for(String invalid:new String[]{null,"","unknown","unavailable","on","invalid"})check(AccessStatus.availabilityReported(invalid,true)!=AccessStatus.AVAILABLE);
        for(String invalid:new String[]{null,"","unknown","unavailable","off","invalid"})check(AccessStatus.availabilityReported(invalid,false)!=AccessStatus.AVAILABLE);
        DoorProfile reversed=DoorProfile.live(null,"Test",DoorProfile.Type.BUTTON,true,true,"button.test","binary_sensor.test","","binary_sensor.online",DoorProfile.Icon.KEY,true,true);
        check(reversed.contactInverted&&reversed.availabilityInverted&&reversed.biometric&&reversed.confirmation);
        DoorProfile absent=DoorProfile.live(null,"Test",DoorProfile.Type.BUTTON,true,false,"button.test","","","",DoorProfile.Icon.AUTO,true,true);
        check(!absent.contactInverted&&!absent.availabilityInverted);
        ServerProfiles named=new ServerProfiles(new HaCredentials("https://one.invalid","abcdefghijklmnopqrstuvwxyz1234567890"),new DoorList()).withName(" Home ");
        ServerProfiles two=named.add(new HaCredentials("https://two.invalid","abcdefghijklmnopqrstuvwxyz1234567890"),"Office");
        check(two.displayName().equals("Office")&&two.select(named.credentials.origin).displayName().equals("Home"));
        check(two.removeActive().displayName().equals("Home")&&two.withDoors(new DoorList()).displayName().equals("Office"));
        DoorList widgetDoors=new DoorList();widgetDoors.add(reversed);
        ServerProfiles widgetSession=two.withDoors(widgetDoors);
        AccessTarget target=AccessTarget.resolve(widgetSession,reversed.id);
        check(target!=null&&target.server.credentials.origin.equals(two.credentials.origin)&&target.door.id.equals(reversed.id));
        check(AccessTarget.resolve(widgetSession.select(named.credentials.origin),reversed.id)!=null);
        check(AccessTarget.resolve(widgetSession,"not-present")==null&&AccessTarget.resolve(widgetSession,null)==null);
        ServerProfiles duplicate=new ServerProfiles(two.credentials,widgetDoors,two.name,java.util.Collections.singletonList(named.withDoors(widgetDoors)));
        check(AccessTarget.resolve(duplicate,reversed.id)==null);
        WidgetSnapshot widgetState=WidgetSnapshot.from(reversed,java.util.Arrays.asList(
            new HaEntity("button.test","","unknown"),new HaEntity("binary_sensor.test","","on"),new HaEntity("binary_sensor.online","","off")));
        check(widgetState.availability==AccessStatus.AVAILABLE&&widgetState.position==AccessStatus.CLOSED&&widgetState.lock==null);
        WidgetSnapshot unknownWidget=WidgetSnapshot.from(reversed,java.util.Collections.emptyList());
        check(unknownWidget.availability==AccessStatus.UNKNOWN&&unknownWidget.position==null);
        WidgetSnapshot offlineWidget=WidgetSnapshot.from(reversed,java.util.Arrays.asList(new HaEntity("button.test","","unknown"),new HaEntity("binary_sensor.online","","on")));
        check(offlineWidget.availability==AccessStatus.UNAVAILABLE&&offlineWidget.position==null);
        check(WidgetSnapshot.affected(reversed,java.util.Collections.singleton("binary_sensor.online")));
        check(!WidgetSnapshot.affected(reversed,java.util.Collections.singleton("binary_sensor.other")));
        char[] backupPass="test-password-for-fixture-only".toCharArray();
        DoorList backupDoors=new DoorList();backupDoors.add(reversed);
        BackupConfig originalBackup=new BackupConfig(two.withDoors(backupDoors),"system",true,true,true);
        byte[] fixture=originalBackup.encode();
        byte[] encrypted=BackupCrypto.encrypt(fixture,backupPass);
        byte[] decrypted=BackupCrypto.decrypt(encrypted,backupPass);
        check(java.util.Arrays.equals(fixture,decrypted));
        BackupConfig restored=BackupConfig.decode(decrypted);
        check(restored.theme.equals("system")&&restored.compact&&restored.live&&restored.haptic);
        check(restored.session.all().size()==2&&restored.session.name.equals("Office")&&restored.session.others.get(0).name.equals("Home"));
        check(restored.accessCount()==1&&restored.session.doors.all().get(0).id.equals(reversed.id));
        DoorProfile restoredDoor=restored.session.doors.all().get(0);
        check(restoredDoor.contactInverted&&restoredDoor.availabilityInverted&&restoredDoor.biometric&&restoredDoor.confirmation&&restoredDoor.icon==DoorProfile.Icon.KEY);
        check(restored.session.credentials.token.equals(two.credentials.token)&&restored.session.credentials.origin.equals(two.credentials.origin));
        try{BackupConfig.decode(java.util.Arrays.copyOf(fixture,fixture.length-1));throw new AssertionError();}catch(java.io.IOException expected){}
        try{BackupConfig.decode(java.util.Arrays.copyOf(fixture,fixture.length+1));throw new AssertionError();}catch(java.io.IOException expected){}
        check(!java.util.Arrays.equals(encrypted,BackupCrypto.encrypt(fixture,backupPass)));
        check(!new String(encrypted,java.nio.charset.StandardCharsets.ISO_8859_1).contains(two.credentials.token));
        try{BackupCrypto.decrypt(encrypted,"wrong-password-fixture".toCharArray());throw new AssertionError();}catch(java.security.GeneralSecurityException expected){}
        byte[] tampered=encrypted.clone();tampered[tampered.length-1]^=1;
        try{BackupCrypto.decrypt(tampered,backupPass);throw new AssertionError();}catch(java.security.GeneralSecurityException expected){}
        try{BackupCrypto.decrypt(java.util.Arrays.copyOf(encrypted,10),backupPass);throw new AssertionError();}catch(java.security.GeneralSecurityException expected){}
        java.util.Arrays.fill(backupPass,'\0');
        LiveReconnectPolicy retry=new LiveReconnectPolicy();
        for(long delay:new long[]{2000,5000,15000,30000,60000})check(retry.nextDelay()==delay);
        check(retry.nextDelay()==-1);check(retry.nextDelay()==-1);retry.reset();check(retry.nextDelay()==2000);
        String journal="https://example.invalid secret\n123 READ_AUTH\n123 NOT_ALLOWED\nname token";
        check(DiagnosticHistory.sanitize(journal).equals("123 READ_AUTH"));
        for(int i=0;i<60;i++)journal=DiagnosticHistory.append(journal,DiagnosticHistory.Code.LIVE_LOST,i);
        check(journal.split("\n").length==50&&journal.startsWith("10 LIVE_LOST")&&journal.endsWith("59 LIVE_LOST"));
        check(!journal.contains("secret")&&!journal.contains("example.invalid"));
        DoorList list=new DoorList();
        DoorProfile a=DoorProfile.live(null,"A",DoorProfile.Type.BUTTON,true,false,"button.test","","","");
        DoorProfile b=DoorProfile.live(null,"B",DoorProfile.Type.LOCK,true,false,"lock.test","","","");
        list.add(a);list.add(b);check(list.all().size()==2);
        list.move(b.id,-1);check(list.all().get(0).id.equals(b.id));
        list.move(b.id,-1);check(list.all().get(0).id.equals(b.id));
        list.update(DoorProfile.live(a.id,"Updated",DoorProfile.Type.SCRIPT,false,false,"script.test","","",""));check(list.all().get(1).name.equals("Updated"));
        DoorProfile c=DoorProfile.live(null,"C",DoorProfile.Type.COVER,true,false,"cover.test","","","");
        list.add(c);check(list.reorder(b.id,c.id));check(list.all().get(0).id.equals(a.id)&&list.all().get(2).id.equals(b.id));
        check(list.reorder(b.id,a.id));check(list.all().get(0).id.equals(b.id)&&list.all().get(2).id.equals(c.id));
        check(!list.reorder(b.id,b.id));check(!list.reorder("missing",a.id));check(!list.reorder(b.id,"missing"));
        list.remove(c.id);list.remove(a.id);check(list.all().size()==1);
        try{list.add(b);throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{DoorProfile.live(null," ",DoorProfile.Type.BUTTON,true,false,"button.test","","","");throw new AssertionError();}catch(IllegalArgumentException expected){}
        DoorProfile live=DoorProfile.live(null,"Test",DoorProfile.Type.LOCK,true,"lock.test","binary_sensor.test","lock.test","binary_sensor.online");
        check(live.entity.equals("lock.test"));
        try{DoorProfile.live(null,"Test",DoorProfile.Type.LOCK,true,"button.test","","","");throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{DoorProfile.live(null,"Test",DoorProfile.Type.BUTTON,true,false,"","","","");throw new AssertionError();}catch(IllegalArgumentException expected){}
        PullRefresh pull=new PullRefresh(12,64);
        pull.start(0,0,true);check(!pull.move(0,8,true));check(pull.move(0,40,true));check(pull.fraction()>0&&pull.fraction()<1);check(!pull.release(40));
        pull.start(0,0,true);check(pull.move(0,70,true));check(pull.fraction()==1);check(pull.release(70));check(!pull.active());
        pull.start(0,0,true);check(pull.move(0,90,true));check(pull.move(0,10,true));check(!pull.release(10));
        pull.start(0,0,false);check(!pull.move(0,100,true));check(!pull.release(100));
        pull.start(0,0,true);check(!pull.move(30,5,true));check(!pull.move(0,100,true));check(!pull.release(100));
        pull.start(0,0,true);check(!pull.move(0,30,false));check(!pull.release(100));
        pull.start(0,0,true);check(pull.move(0,100,true));pull.cancel();check(!pull.release(100));
        check(HaCredentials.securityPage(" https://example.invalid:8123/ ").equals("https://example.invalid:8123/profile/security"));
        check(HaCredentials.securityPage("https://[::1]:8123").equals("https://[::1]:8123/profile/security"));
        for(String url:new String[]{"","http://example.invalid","https://user@example.invalid","https://example.invalid/path","https://example.invalid?token=secret","https://example.invalid#secret","javascript:alert(1)","https://example.invalid:0","https://example.invalid:65536"}){
            try{HaCredentials.securityPage(url);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        String fake="abcdefghijklmnopqrstuvwxyz1234567890";
        check(new HaCredentials("https://example.invalid:8123/",fake).origin.equals("https://example.invalid:8123"));
        for(String url:new String[]{"http://example.invalid","https://user@example.invalid","https://example.invalid/api","https://example.invalid?x=1","https://example.invalid#x"}){
            try{new HaCredentials(url,fake);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
        try{new HaCredentials("https://example.invalid",fake+"\r\n");throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(DoorAction.OPEN_LOCK.path(live).equals("/api/services/lock/open"));
        check(DoorAction.UNLOCK.path(live).equals("/api/services/lock/unlock"));
        check(!DoorAction.OPEN_LOCK.supports("locked",0));
        check(DoorAction.OPEN_LOCK.supports("locked",1));
        check(!DoorAction.OPEN_LOCK.supports("jammed",1));
        check(DoorAction.PRESS.supports("unknown",0));
        check(!DoorAction.PRESS.supports("unavailable",0));
        check(!DoorAction.CLOSE_COVER.supports("open",1));
        try{DoorAction.PRESS.path(live);throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(DoorAction.PRESS.path(a).equals("/api/services/button/press"));
        check(AccessStatus.device(null,DoorProfile.Type.LOCK)==AccessStatus.UNKNOWN);
        check(AccessStatus.device(new HaEntity("button.test","","unknown"),DoorProfile.Type.BUTTON)==AccessStatus.AVAILABLE);
        check(AccessStatus.device(new HaEntity("button.test","","unavailable"),DoorProfile.Type.BUTTON)==AccessStatus.UNAVAILABLE);
        check(AccessStatus.lock(new HaEntity("lock.test","","unlocked"))==AccessStatus.UNLOCKED);
        check(AccessStatus.lock(new HaEntity("lock.test","","locked")).positive());
        check(AccessStatus.lock(new HaEntity("lock.test","","jammed"))==AccessStatus.JAMMED);
        check(AccessStatus.contact(new HaEntity("binary_sensor.test","","off"))==AccessStatus.CLOSED);
        check(AccessStatus.contact(new HaEntity("binary_sensor.test","","on"))==AccessStatus.OPEN);
        check(AccessStatus.contact(null)==AccessStatus.UNKNOWN);
        check(AccessStatus.availability(new HaEntity("binary_sensor.test","","off"))==AccessStatus.UNAVAILABLE);
        check(AccessStatus.availability(new HaEntity("binary_sensor.test","","on"))==AccessStatus.AVAILABLE);
        check(AccessStatus.cover(new HaEntity("cover.test","","closing"))==AccessStatus.CLOSING);
        check(!AccessStatus.UNKNOWN.positive()&&!AccessStatus.UNLOCKED.positive());
        check(AccessStatus.UNAVAILABLE.error()&&AccessStatus.JAMMED.error());
        check(!AccessStatus.UNKNOWN.error()&&!AccessStatus.OPEN.error()&&!AccessStatus.LOCKED.error());
        DoorProfile custom=DoorProfile.live(null,"Gate",DoorProfile.Type.COVER,true,true,"cover.test","","","",DoorProfile.Icon.GATE);
        check(custom.icon==DoorProfile.Icon.GATE&&custom.biometric);
        check(a.icon==DoorProfile.Icon.AUTO);
        check(DoorAction.STOP_COVER.supports("opening",8)&&!DoorAction.STOP_COVER.supports("opening",1));
        check(DoorAction.STOP_COVER.path(custom).equals("/api/services/cover/stop_cover"));
        ServerProfiles first=new ServerProfiles(new HaCredentials("https://one.example",fake),list);
        ServerProfiles second=first.add(new HaCredentials("https://two.example",fake));
        check(second.doors.all().isEmpty()&&second.others.size()==1);
        DoorList otherDoors=new DoorList();otherDoors.add(custom);second=second.withDoors(otherDoors);
        ServerProfiles back=second.select("https://one.example");
        check(back.doors.all().size()==list.all().size()&&back.others.get(0).doors.all().get(0)==custom);
        check(back.removeActive().credentials.origin.equals("https://two.example"));
        try{back.withCredentials(new HaCredentials("https://two.example",fake));throw new AssertionError();}catch(IllegalArgumentException expected){}
        try{back.add(new HaCredentials("https://two.example",fake));throw new AssertionError();}catch(IllegalArgumentException expected){}
        check(first.removeActive()==null);
        // A stopped connection cannot synchronously close a socket from the UI caller.
        java.util.List<Runnable> closes=new java.util.ArrayList<>();
        java.util.concurrent.atomic.AtomicInteger closed=new java.util.concurrent.atomic.AtomicInteger();
        LiveConnectionLifetime lifetime=new LiveConnectionLifetime(closes::add);
        check(lifetime.attach(()->closed.incrementAndGet()));
        lifetime.close();lifetime.close();
        check(lifetime.isClosed()&&closed.get()==0&&closes.size()==1);
        closes.remove(0).run();check(closed.get()==1);
        check(!lifetime.attach(()->closed.incrementAndGet())&&closed.get()==2);
        // High-frequency events maintain only the newest state and one scheduled UI delivery.
        LiveUpdateQueue queue=new LiveUpdateQueue();
        check(queue.snapshot(java.util.Collections.singletonList(new HaEntity("lock.test","","locked"))));
        for(int i=0;i<10000;i++)check(!queue.changed("lock.test",new HaEntity("lock.test","","unlocked")));
        check(!queue.changed("binary_sensor.test",null));
        LiveUpdateQueue.Batch batch=queue.drain();
        check(batch.snapshot.size()==1&&batch.changes.size()==2&&!batch.disconnected);
        check(batch.changes.get("lock.test").state.equals("unlocked")&&batch.changes.containsKey("binary_sensor.test"));
        check(queue.changed("lock.test",new HaEntity("lock.test","","locked")));
        check(!queue.disconnect()&&!queue.changed("lock.test",new HaEntity("lock.test","","unlocked")));
        check(queue.drain().disconnected);
        check(!queue.changed("lock.test",null));
        // The socket may be obtained only after the user has left the foreground.
        byte[] body={1,2,3};
        java.io.ByteArrayOutputStream wire=new java.io.ByteArrayOutputStream();
        java.util.concurrent.atomic.AtomicBoolean permit=new java.util.concurrent.atomic.AtomicBoolean(false);
        check(!CommandTransmission.write(()->{throw new AssertionError("must not connect");},body,permit::get));
        permit.set(true);
        check(!CommandTransmission.write(()->{permit.set(false);return wire;},body,permit::get));
        check(wire.size()==0);
        permit.set(true);
        check(CommandTransmission.write(()->wire,body,permit::get));
        check(java.util.Arrays.equals(body,wire.toByteArray()));
        // A failed write must propagate, not retry and risk a duplicate door command.
        java.util.concurrent.atomic.AtomicInteger opened=new java.util.concurrent.atomic.AtomicInteger();
        try{
            CommandTransmission.write(()->{opened.incrementAndGet();return new java.io.OutputStream(){
                @Override public void write(int b)throws java.io.IOException{throw new java.io.IOException("fixture");}
            };},body,permit::get);
            throw new AssertionError("write failure not propagated");
        }catch(java.io.IOException expected){check(opened.get()==1);}
        // A helper button uses only the helper's press service and retains action guards.
        DoorProfile helper=DoorProfile.live(null,"Test helper",DoorProfile.Type.INPUT_BUTTON,true,false,
            "input_button.demo_gate","","","",DoorProfile.Icon.AUTO,false,false,"sensor.demo_gate_battery");
        check(DoorAction.PRESS_HELPER.path(helper).equals("/api/services/input_button/press"));
        check(DoorAction.PRESS_HELPER.supports("unknown",0)&&!DoorAction.PRESS_HELPER.supports("unavailable",0));
        check(AccessStatus.device(new HaEntity(helper.entity,"","unknown"),helper.type)==AccessStatus.AVAILABLE);
        try{DoorAction.PRESS.path(helper);throw new AssertionError();}catch(IllegalArgumentException expected){}
        HaEntity battery=new HaEntity(helper.batteryEntity,"Battery","72.5",0,"battery","%");
        check(battery.batteryPercent()==72.5&&EntitySuggestion.likely(helper.entity,battery,EntitySuggestion.Role.BATTERY));
        check(!EntitySuggestion.likely("lock.other_gate",battery,EntitySuggestion.Role.BATTERY));
        check(!EntitySuggestion.likely(helper.entity,new HaEntity("sensor.demo_gate_power","","99",0,"power","%"),EntitySuggestion.Role.BATTERY));
        check(EntitySuggestion.likely(helper.entity,new HaEntity("binary_sensor.demo_gate_contact","","on",0,"door",""),EntitySuggestion.Role.CONTACT));
        check(!EntitySuggestion.likely(helper.entity,new HaEntity("binary_sensor.demo_gate_motion","","on",0,"motion",""),EntitySuggestion.Role.CONTACT));
        check(!EntitySuggestion.likely("lock.demo_other",battery,EntitySuggestion.Role.BATTERY));
        for(String invalid:new String[]{"unknown","unavailable","NaN","Infinity","-1","101","2e1"," 10","0x20"})
            check(new HaEntity("sensor.test_battery","",invalid,0,"battery","%").batteryPercent()==null);
        check(new HaEntity("sensor.test_battery","","0",0,"battery","%").batteryPercent()==0);
        check(new HaEntity("sensor.test_battery","","100",0,"battery","%").batteryPercent()==100);
        check(new HaEntity("sensor.test_battery","","50",0,"battery","V").batteryPercent()==null);
        DoorList helpers=new DoorList();helpers.add(helper);
        BackupConfig upgraded=new BackupConfig(two.withDoors(helpers),"system",false,true,false);
        DoorProfile helperRestored=BackupConfig.decode(upgraded.encode()).session.doors.all().get(0);
        check(helperRestored.batteryEntity.equals(helper.batteryEntity)&&helperRestored.type==helper.type&&helperRestored.confirmation);
        // Explicit fixture of the previous backup format, without a battery field.
        java.io.ByteArrayOutputStream oldBytes=new java.io.ByteArrayOutputStream();
        try(java.io.DataOutputStream oldOut=new java.io.DataOutputStream(oldBytes)){
            oldOut.writeInt(1);oldOut.writeUTF("system");oldOut.writeBoolean(false);oldOut.writeBoolean(false);oldOut.writeBoolean(false);
            oldOut.writeInt(1);oldOut.writeUTF("https://old.invalid");oldOut.writeUTF("abcdefghijklmnopqrstuvwxyz1234567890");oldOut.writeUTF("");
            oldOut.writeInt(1);oldOut.writeUTF(reversed.id);oldOut.writeUTF(reversed.name);oldOut.writeUTF(reversed.type.name());
            oldOut.writeBoolean(reversed.confirmation);oldOut.writeBoolean(reversed.biometric);
            oldOut.writeUTF(reversed.entity);oldOut.writeUTF(reversed.contactEntity);oldOut.writeUTF(reversed.lockEntity);oldOut.writeUTF(reversed.availabilityEntity);
            oldOut.writeUTF(reversed.icon.name());oldOut.writeBoolean(reversed.contactInverted);oldOut.writeBoolean(reversed.availabilityInverted);
        }
        DoorProfile oldRestored=BackupConfig.decode(oldBytes.toByteArray()).session.doors.all().get(0);
        check(oldRestored.id.equals(reversed.id)&&oldRestored.batteryEntity.isEmpty()&&oldRestored.contactInverted);
        // Acknowledgements expire, even when a refresh re-renders the UI.
        ActionFeedback feedback=new ActionFeedback();
        feedback.set("sent",ActionFeedback.Kind.ACKNOWLEDGED,100);
        check(!feedback.expire(3099)&&feedback.message().equals("sent"));
        check(feedback.expire(3100)&&feedback.message().isEmpty());
        feedback.set("pending",ActionFeedback.Kind.PENDING,4000);
        check(!feedback.expire(10000)&&feedback.message().equals("pending"));
        feedback.set("sent",ActionFeedback.Kind.ACKNOWLEDGED,10000);
        feedback.set("uncertain",ActionFeedback.Kind.WARNING,11000);
        check(!feedback.expire(13000)&&feedback.message().equals("uncertain"));
        feedback.set("sent",ActionFeedback.Kind.ACKNOWLEDGED,14000);
        feedback.set("new",ActionFeedback.Kind.ACKNOWLEDGED,16000);
        check(!feedback.expire(17000)&&feedback.message().equals("new"));
        check(feedback.expire(19000)&&feedback.message().isEmpty());
        feedback.set("sent",ActionFeedback.Kind.ACKNOWLEDGED,20000);
        feedback.clear();
        check(!feedback.expire(23000)&&feedback.message().isEmpty());
        System.out.println("DoorList and security model tests passed");
    }
}
