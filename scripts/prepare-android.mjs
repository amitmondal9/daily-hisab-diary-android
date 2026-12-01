import fs from 'node:fs';

const root='android/app/src/main';
const javaDir=`${root}/java/com/amitmondal/dailyhisab`;
fs.mkdirSync(javaDir,{recursive:true});

fs.writeFileSync(`${javaDir}/MainActivity.java`, `package com.amitmondal.dailyhisab;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        registerPlugin(SmsSyncPlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }
}
`);

fs.copyFileSync('native/SmsSyncPlugin.java',`${javaDir}/SmsSyncPlugin.java`);

const manifestPath=`${root}/AndroidManifest.xml`;
let manifest=fs.readFileSync(manifestPath,'utf8');
if(!manifest.includes('android.permission.READ_SMS')){
  manifest=manifest.replace('<uses-permission android:name="android.permission.INTERNET" />','<uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.READ_SMS" />');
}
fs.writeFileSync(manifestPath,manifest);
console.log('Android SMS plugin prepared.');
