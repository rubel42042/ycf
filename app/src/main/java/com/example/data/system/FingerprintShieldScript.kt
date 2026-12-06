package com.example.data.system

import com.example.data.local.CloneInstanceEntity
import org.json.JSONObject
import java.util.TimeZone
import kotlin.math.abs

object FingerprintShieldScript {

    fun buildInjectionScript(
        clone: CloneInstanceEntity,
        desktopMode: Boolean = clone.desktopMode,
        preloadedLocalStorageByOrigin: Map<String, String> = emptyMap(),
    ): String {
        val seed = abs(clone.virtualCanvasSeed)
        val rawUa = if (desktopMode) {
            CloneSandboxManager.buildDesktopUserAgent(clone.virtualUserAgent, seed)
        } else {
            clone.virtualUserAgent.ifBlank {
                "Mozilla/5.0 (Linux; Android ${clone.virtualOsVersion}; ${clone.virtualDeviceProfile}) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.0.0 Mobile Safari/537.36"
            }
        }
        val chromeMajor = CloneSandboxManager.extractChromeMajor(rawUa)
        val ua = jsQuote(rawUa)
        val uaAppVersion = jsQuote(rawUa.removePrefix("Mozilla/"))
        val platformJs = jsQuote(
            if (desktopMode) CloneSandboxManager.desktopPlatformLabel(seed) else "Linux armv8l"
        )
        val uaDataPlatform = jsQuote(
            if (desktopMode) CloneSandboxManager.desktopUaDataPlatform(seed) else "Android"
        )
        val uaDataArch = jsQuote(if (desktopMode) "x86" else "arm")
        val model = jsQuote(if (desktopMode) "" else clone.virtualDeviceProfile)
        val osVer = jsQuote(if (desktopMode) "10.0.0" else clone.virtualOsVersion)
        val uaDataMobile = !desktopMode
        val touchPoints = if (desktopMode) 0 else 5

        val (screenW, screenH) = if (desktopMode) {
            CloneSandboxManager.desktopScreenSize(seed)
        } else {
            clone.virtualScreenWidth to clone.virtualScreenHeight
        }
        val pixelRatio = if (desktopMode) 1.0f else clone.virtualPixelRatio
        val orientationType = jsQuote(if (desktopMode) "landscape-primary" else "portrait-primary")

        val locale = jsQuote(clone.virtualLocale)
        val langShort = jsQuote(clone.virtualLocale.substringBefore("-"))
        val timezone = jsQuote(clone.virtualTimezone)
        val gpuVendor = jsQuote(
            if (desktopMode) "Google Inc. (NVIDIA)" else clone.virtualGpuVendor
        )
        val gpuRenderer = jsQuote(
            if (desktopMode) "ANGLE (NVIDIA, NVIDIA GeForce RTX 3060 Direct3D11 vs_5_0 ps_5_0)" else clone.virtualGpuRenderer
        )
        val tzOffsetMinutes = computeTimezoneOffsetMinutes(clone.virtualTimezone)
        val batteryLevel = String.format(java.util.Locale.US, "%.2f", 0.38 + ((seed % 58) / 100.0))
        val batteryCharging = if (desktopMode) true else (seed % 2 == 0)
        val downlinkMbps = String.format(java.util.Locale.US, "%.1f", 4.5 + (seed % 25))
        val rttMs = 30 + (seed % 70)
        val fakeQuotaBytes = (64L + (seed % 192)) * 1024L * 1024L * 1024L
        val fakeUsageBytes = (128L + (seed % 900)) * 1024L * 1024L
        val preloadedJson = if (preloadedLocalStorageByOrigin.isEmpty()) "{}" else JSONObject(preloadedLocalStorageByOrigin).toString()

        return buildString {
            append("(function(){try{")
            if (preloadedLocalStorageByOrigin.isNotEmpty()) {
                append(
                    """
                    try{
                      const __mcStore=$preloadedJson;
                      const __origin=window.location.origin;
                      if(__origin&&__mcStore[__origin]){
                        const __entries=JSON.parse(__mcStore[__origin]);
                        Object.keys(__entries).forEach(k=>{
                          if(localStorage.getItem(k)===null){localStorage.setItem(k,__entries[k]);}
                        });
                      }
                    }catch(e){}
                    """.trimIndent()
                )
            }

            if (desktopMode) {
                append(buildDesktopViewportSnippet(screenW))
            }

            if (clone.antiFingerprintEnabled) {
                append(
                    """
                    if(!window.__mcShieldApplied){
                    window.__mcShieldApplied=true;
                    const def=(obj,prop,val)=>{try{Object.defineProperty(obj,prop,{get:()=>val,configurable:true});}catch(e){}};
                    def(Navigator.prototype,'userAgent',$ua);
                    def(Navigator.prototype,'appVersion',$uaAppVersion);
                    def(Navigator.prototype,'platform',$platformJs);
                    def(Navigator.prototype,'vendor','Google Inc.');
                    def(Navigator.prototype,'hardwareConcurrency',${clone.virtualCpuCores});
                    def(Navigator.prototype,'deviceMemory',${clone.virtualRamGb});
                    def(Navigator.prototype,'language',$locale);
                    def(Navigator.prototype,'languages',Object.freeze([$locale,$langShort]));
                    def(Navigator.prototype,'maxTouchPoints',$touchPoints);
                    def(Navigator.prototype,'webdriver',false);
                    def(Navigator.prototype,'doNotTrack','1');
                    try{
                      if(!window.chrome){
                        Object.defineProperty(window,'chrome',{
                          value:{app:{isInstalled:false},runtime:{}},
                          writable:true,
                          configurable:true
                        });
                      }
                    }catch(e){}
                    try{Navigator.prototype.getGamepads=()=>[];}catch(e){}
                    try{
                      if(navigator.storage&&navigator.storage.estimate){
                        navigator.storage.estimate=async()=>({quota:$fakeQuotaBytes,usage:$fakeUsageBytes,usageDetails:{}});
                      }
                    }catch(e){}
                    try{
                      if(window.speechSynthesis){
                        window.speechSynthesis.getVoices=()=>[];
                      }
                    }catch(e){}
                    try{
                      const uaBrands=[
                        {brand:'Chromium',version:'$chromeMajor'},
                        {brand:'Google Chrome',version:'$chromeMajor'},
                        {brand:'Not(A:Brand',version:'99'}
                      ];
                      const uaData={
                        brands:uaBrands,
                        mobile:$uaDataMobile,
                        platform:$uaDataPlatform,
                        getHighEntropyValues:async()=>({
                          architecture:$uaDataArch,
                          bitness:'64',
                          brands:uaBrands,
                          fullVersionList:uaBrands.map(b=>({brand:b.brand,version:b.version+'.0.0.0'})),
                          mobile:$uaDataMobile,
                          model:$model,
                          platform:$uaDataPlatform,
                          platformVersion:$osVer,
                          uaFullVersion:'$chromeMajor.0.0.0'
                        }),
                        toJSON:()=>({brands:uaBrands,mobile:$uaDataMobile,platform:$uaDataPlatform})
                      };
                      def(Navigator.prototype,'userAgentData',uaData);
                    }catch(e){}
                    try{
                      const fakeBattery={
                        charging:$batteryCharging,
                        chargingTime:$batteryCharging?1800:Infinity,
                        dischargingTime:$batteryCharging?Infinity:14200,
                        level:$batteryLevel,
                        addEventListener:()=>{},
                        removeEventListener:()=>{}
                      };
                      Navigator.prototype.getBattery=async()=>fakeBattery;
                    }catch(e){}
                    try{
                      const fakeConn={
                        effectiveType:'4g',
                        downlink:$downlinkMbps,
                        rtt:$rttMs,
                        saveData:false,
                        addEventListener:()=>{},
                        removeEventListener:()=>{}
                      };
                      def(Navigator.prototype,'connection',fakeConn);
                    }catch(e){}
                    def(Screen.prototype,'width',$screenW);
                    def(Screen.prototype,'height',$screenH);
                    def(Screen.prototype,'availWidth',$screenW);
                    def(Screen.prototype,'availHeight',$screenH);
                    def(Screen.prototype,'colorDepth',24);
                    def(Screen.prototype,'pixelDepth',24);
                    try{
                      def(Screen.prototype,'orientation',{
                        type:$orientationType,
                        angle:0,
                        onchange:null,
                        addEventListener:()=>{},
                        removeEventListener:()=>{},
                        lock:async()=>{},
                        unlock:()=>{}
                      });
                    }catch(e){}
                    def(window,'devicePixelRatio',$pixelRatio);
                    def(window,'outerWidth',$screenW);
                    def(window,'outerHeight',$screenH);
                    def(window,'screenX',0);
                    def(window,'screenY',0);
                    def(window,'screenLeft',0);
                    def(window,'screenTop',0);
                    try{
                      const origResolved=Intl.DateTimeFormat.prototype.resolvedOptions;
                      Intl.DateTimeFormat.prototype.resolvedOptions=function(){
                        const r=origResolved.apply(this,arguments);
                        r.timeZone=$timezone;
                        r.locale=$locale;
                        return r;
                      };
                      Date.prototype.getTimezoneOffset=function(){return $tzOffsetMinutes;};
                    }catch(e){}
                    const patchGl=(Proto)=>{
                      if(!Proto||!Proto.prototype)return;
                      const orig=Proto.prototype.getParameter;
                      Proto.prototype.getParameter=function(p){
                        if(p===7936||p===37445)return $gpuVendor;
                        if(p===7937||p===37446)return $gpuRenderer;
                        if(p===35724)return 'WebGL GLSL ES 3.00 (MultiClone Virtual)';
                        return orig.apply(this,arguments);
                      };
                    };
                    patchGl(window.WebGLRenderingContext);
                    patchGl(window.WebGL2RenderingContext);
                    try{
                      const seed=$seed;
                      const origToDataURL=HTMLCanvasElement.prototype.toDataURL;
                      const origToBlob=HTMLCanvasElement.prototype.toBlob;
                      const makeJitteredCopy=(src)=>{
                        try{
                          if(!src||src.width<=0||src.height<=0)return null;
                          const copy=document.createElement('canvas');
                          copy.width=src.width;
                          copy.height=src.height;
                          const cctx=copy.getContext('2d');
                          if(!cctx)return null;
                          cctx.drawImage(src,0,0);
                          const x=seed%Math.max(1,copy.width);
                          const y=Math.floor(seed/7)%Math.max(1,copy.height);
                          const img=cctx.getImageData(x,y,1,1);
                          img.data[0]=(img.data[0]^((seed%13)+1))&255;
                          img.data[2]=(img.data[2]^((seed%19)+1))&255;
                          cctx.putImageData(img,x,y);
                          return copy;
                        }catch(e){return null;}
                      };
                      HTMLCanvasElement.prototype.toDataURL=function(){
                        const copy=makeJitteredCopy(this);
                        return copy?origToDataURL.apply(copy,arguments):origToDataURL.apply(this,arguments);
                      };
                      HTMLCanvasElement.prototype.toBlob=function(){
                        const copy=makeJitteredCopy(this);
                        return copy?origToBlob.apply(copy,arguments):origToBlob.apply(this,arguments);
                      };
                      const origGetImg=CanvasRenderingContext2D.prototype.getImageData;
                      CanvasRenderingContext2D.prototype.getImageData=function(){
                        const img=origGetImg.apply(this,arguments);
                        if(img&&img.data&&img.data.length>4){
                          img.data[0]=(img.data[0]^((seed%7)+1))&255;
                        }
                        return img;
                      };
                      const origAudio=AudioBuffer.prototype.getChannelData;
                      AudioBuffer.prototype.getChannelData=function(){
                        const d=origAudio.apply(this,arguments);
                        if(d&&d.length>0){d[0]=d[0]+(((seed%31)+1)*1e-6);}
                        return d;
                      };
                      if(window.AnalyserNode&&AnalyserNode.prototype.getFloatFrequencyData){
                        const origFreq=AnalyserNode.prototype.getFloatFrequencyData;
                        AnalyserNode.prototype.getFloatFrequencyData=function(arr){
                          origFreq.apply(this,arguments);
                          if(arr&&arr.length>0){arr[0]=arr[0]+((seed%11)*0.001);}
                        };
                      }
                      const subJitter=((seed%9)+1)*0.00001;
                      const origRect=Element.prototype.getBoundingClientRect;
                      Element.prototype.getBoundingClientRect=function(){
                        const r=origRect.apply(this,arguments);
                        if(r.width>0&&r.height>0){
                          return new DOMRect(r.x,r.y,r.width+subJitter,r.height);
                        }
                        return r;
                      };
                    }catch(e){}
                    """.trimIndent()
                )
            }
            if (clone.blockSensors) {
                append(
                    """
                    try{
                      const denied=()=>({code:1,message:'Blocked by MultiClone Shield'});
                      if(navigator.geolocation){
                        navigator.geolocation.getCurrentPosition=(s,e)=>{if(e)e(denied());};
                        navigator.geolocation.watchPosition=(s,e)=>{if(e)e(denied());return -1;};
                        navigator.geolocation.clearWatch=()=>{};
                      }
                      if(navigator.mediaDevices){
                        navigator.mediaDevices.enumerateDevices=async()=>[];
                        navigator.mediaDevices.getUserMedia=async()=>{throw new DOMException('Blocked by MultiClone Shield','NotAllowedError');};
                        navigator.mediaDevices.getDisplayMedia=async()=>{throw new DOMException('Blocked by MultiClone Shield','NotAllowedError');};
                      }
                      if(navigator.clipboard){
                        navigator.clipboard.readText=async()=>{throw new DOMException('Clipboard blocked by MultiClone Shield','NotAllowedError');};
                        navigator.clipboard.read=async()=>{throw new DOMException('Clipboard blocked by MultiClone Shield','NotAllowedError');};
                      }
                      if(navigator.permissions&&navigator.permissions.query){
                        const origPermQuery=navigator.permissions.query.bind(navigator.permissions);
                        const blockedPerms=new Set(['geolocation','camera','microphone','notifications','clipboard-read','accelerometer','gyroscope','magnetometer','midi','usb','bluetooth']);
                        navigator.permissions.query=async(desc)=>{
                          const name=desc&&desc.name?String(desc.name):'';
                          if(blockedPerms.has(name)){
                            return {state:'denied',name:name,onchange:null,addEventListener:()=>{},removeEventListener:()=>{}};
                          }
                          return origPermQuery(desc);
                        };
                      }
                      ['bluetooth','usb','serial','hid','nfc'].forEach(p=>{
                        try{Object.defineProperty(Navigator.prototype,p,{get:()=>undefined,configurable:true});}catch(e){}
                      });
                      window.DeviceMotionEvent=undefined;
                      window.DeviceOrientationEvent=undefined;
                      window.Accelerometer=undefined;
                      window.Gyroscope=undefined;
                      window.Magnetometer=undefined;
                      window.AbsoluteOrientationSensor=undefined;
                      window.RelativeOrientationSensor=undefined;
                      window.AmbientLightSensor=undefined;
                    }catch(e){}
                    """.trimIndent()
                )
            }
            if (clone.blockWebRtc) {
                append(
                    """
                    try{
                      ['RTCPeerConnection','webkitRTCPeerConnection','mozRTCPeerConnection','RTCDataChannel','RTCSessionDescription','RTCIceCandidate'].forEach(k=>{
                        try{Object.defineProperty(window,k,{get:()=>undefined,configurable:true});}catch(e){try{window[k]=undefined;}catch(e2){}}
                      });
                    }catch(e){}
                    """.trimIndent()
                )
            }
            if (clone.antiFingerprintEnabled) {
                append("}")
            }
            append("}catch(err){}})();")
        }
    }

    fun buildDesktopViewportSnippet(viewportWidth: Int = 1280): String = """
        try{
          if(!window.__mcDesktopViewportApplied){
            window.__mcDesktopViewportApplied=true;
            const __vpTarget='width=$viewportWidth, minimum-scale=0.1, maximum-scale=5.0, user-scalable=yes';
            const __applyDesktopVp=()=>{
              try{
                const head=document.head||document.getElementsByTagName('head')[0];
                if(!head)return;
                const metas=head.querySelectorAll('meta[name="viewport"]');
                if(metas.length>0){
                  for(let i=0;i<metas.length;i++){
                    if(metas[i].getAttribute('content')!==__vpTarget){
                      metas[i].setAttribute('content',__vpTarget);
                    }
                  }
                }else{
                  const m=document.createElement('meta');
                  m.name='viewport';
                  m.content=__vpTarget;
                  head.insertBefore(m,head.firstChild);
                }
              }catch(e){}
            };
            __applyDesktopVp();
            document.addEventListener('DOMContentLoaded',__applyDesktopVp);
            window.addEventListener('load',__applyDesktopVp);
            try{
              const __attachHeadObs=()=>{
                const head=document.head||document.getElementsByTagName('head')[0];
                if(!head)return false;
                const obs=new MutationObserver(()=>__applyDesktopVp());
                obs.observe(head,{childList:true,subtree:true,attributes:true,attributeFilter:['content']});
                return true;
              };
              if(!__attachHeadObs()){
                const rootObs=new MutationObserver(()=>{
                  if(__attachHeadObs()){
                    __applyDesktopVp();
                    rootObs.disconnect();
                  }
                });
                rootObs.observe(document.documentElement||document,{childList:true,subtree:true});
              }
            }catch(e){}
          }
        }catch(e){}
    """.trimIndent()

    fun buildSelfTestHtml(
        clone: CloneInstanceEntity,
        desktopMode: Boolean = clone.desktopMode,
    ): String = """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width,initial-scale=1"/>
          <title>MultiClone Isolation Verification</title>
          <style>
            body{background:#090E1A;color:#EBF2FA;font-family:system-ui,sans-serif;padding:16px;margin:0;}
            .badge{display:inline-block;background:#003847;color:#00D4FF;padding:4px 10px;border-radius:99px;font-size:12px;font-weight:700;}
            h2{margin:10px 0 4px;font-size:20px;}
            p{color:#9FB0C7;font-size:13px;margin:0 0 14px;}
            .card{background:#131D33;border:1px solid #223049;border-radius:14px;padding:12px;margin-bottom:10px;}
            .k{color:#9FB0C7;font-size:11px;text-transform:uppercase;letter-spacing:.5px;}
            .v{color:#00D4FF;font-family:monospace;font-size:13px;word-break:break-all;margin-top:3px;}
            .ok{color:#2DE1C2;}
          </style>
        </head>
        <body>
          <span class="badge">CLONE #${clone.cloneNumber} • LIVE FINGERPRINT AUDIT</span>
          <h2>${escapeHtml(clone.customLabel)}</h2>
          <p>Measured live inside this WebView instance via JavaScript APIs:</p>
          <div id="results">Running live diagnostics...</div>
          <script>
            (async function(){
              const rows = [];
              const add = (k, v, ok=false) => rows.push('<div class="card"><div class="k">'+k+'</div><div class="v '+(ok?'ok':'')+'">'+v+'</div></div>');
              add('Viewport Mode', ${if (desktopMode) "'Desktop Mode (Full Page Fit)'" else "'Mobile Mode'"}, true);
              add('Navigator User-Agent', navigator.userAgent);
              try {
                const he = await navigator.userAgentData.getHighEntropyValues(['model','platform','platformVersion']);
                add('Client Hints Platform / Model', he.platform + (he.model ? ' • ' + he.model : '') + ' (' + he.platformVersion + ')', true);
              } catch(e) { add('Client Hints', 'Unavailable'); }
              add('CPU Cores & RAM', navigator.hardwareConcurrency + ' Cores • ' + navigator.deviceMemory + ' GB');
              add('Screen & Pixel Ratio', screen.width + 'x' + screen.height + ' @ ' + window.devicePixelRatio + 'x');
              add('Timezone & Locale', Intl.DateTimeFormat().resolvedOptions().timeZone + ' (' + navigator.language + ')');
              try {
                const b = await navigator.getBattery();
                add('Spoofed Battery', Math.round(b.level*100) + '% (charging: ' + b.charging + ')', true);
              } catch(e) {}
              try {
                const est = await navigator.storage.estimate();
                add('Virtualized Storage Quota', Math.round(est.quota / (1024*1024*1024)) + ' GB virtualized', true);
              } catch(e) {}
              try {
                const gl = document.createElement('canvas').getContext('webgl');
                add('WebGL Vendor / Renderer', gl.getParameter(37445) + ' / ' + gl.getParameter(37446), true);
              } catch(e) { add('WebGL', 'Blocked'); }
              try {
                const c = document.createElement('canvas'); c.width=120; c.height=30;
                const ctx = c.getContext('2d'); ctx.font='14px sans-serif'; ctx.fillText('MultiClone#${clone.cloneNumber}', 4, 20);
                const d = c.toDataURL();
                let h=0; for(let i=0;i<d.length;i++){h=((h<<5)-h)+d.charCodeAt(i);h|=0;}
                add('Unique Canvas Hash', '0x' + (h>>>0).toString(16), true);
              } catch(e) { add('Canvas', 'Error'); }
              if (typeof RTCPeerConnection === 'undefined') {
                add('WebRTC IP Leak Guard', 'BLOCKED (Disabled - Zero IP Leak)', true);
              } else {
                try {
                  new RTCPeerConnection();
                  add('WebRTC IP Leak Guard', 'NOT BLOCKED');
                } catch(e) {
                  add('WebRTC IP Leak Guard', 'BLOCKED (' + e.message + ')', true);
                }
              }
              try {
                await new Promise((res, rej) => navigator.geolocation.getCurrentPosition(res, rej));
                add('GPS Location Access', 'Allowed');
              } catch(e) {
                add('GPS Location Access', 'BLOCKED (' + e.message + ')', true);
              }
              const hwBlocked = (typeof navigator.bluetooth === 'undefined' && typeof navigator.usb === 'undefined');
              add('Hardware Peripherals (BT/USB/NFC)', hwBlocked ? 'BLOCKED' : 'Exposed', hwBlocked);
              add('Motion Sensors (Accel/Gyro)', (typeof DeviceMotionEvent === 'undefined' ? 'BLOCKED' : 'Exposed'), typeof DeviceMotionEvent === 'undefined');
              document.getElementById('results').innerHTML = rows.join('');
            })();
          </script>
        </body>
        </html>
    """.trimIndent()

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    fun buildDumpLocalStorageScript(): String = """
        (function(){
          try{
            const out={};
            for(let i=0;i<localStorage.length;i++){
              const k=localStorage.key(i);
              if(k!==null) out[k]=localStorage.getItem(k);
            }
            return JSON.stringify(out);
          }catch(e){return '{}';}
        })();
    """.trimIndent()

    private fun jsQuote(value: String): String = buildString(value.length + 4) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003C")
                '>' -> append("\\u003E")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    private fun computeTimezoneOffsetMinutes(tzId: String): Int {
        val tz = TimeZone.getTimeZone(tzId)
        val offsetMs = tz.getOffset(System.currentTimeMillis())
        return -(offsetMs / 60_000)
    }
}
