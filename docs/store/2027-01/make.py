import sys,json,threading,http.server,functools
from concurrent.futures import ThreadPoolExecutor
from playwright.sync_api import sync_playwright
from PIL import Image
S=sys.argv[1]; O=sys.argv[2]
class H(http.server.SimpleHTTPRequestHandler):
    def log_message(self,*a): pass
srv=http.server.ThreadingHTTPServer(('127.0.0.1',0),functools.partial(H,directory=S+'/shot')); threading.Thread(target=srv.serve_forever,daemon=True).start()
B=f'http://127.0.0.1:{srv.server_port}/'
SF='ipo/shriram-food-industry-2026'; OLD=('old/','2026-12-29T19:30:00Z'); NEW=('','2027-01-01T11:55:00Z')
# name, data, route, theme, lang, heading to scroll to
J=[('home',OLD,'home','light','en',''),('detail',OLD,SF,'light','en',''),('money',OLD,SF,'light','en','Your money, if you get shares'),
('dates',OLD,SF,'light','en','Key dates'),('result',NEW,SF,'light','en',''),('proof',NEW,'proof','light','en','Every call, newest first'),('hindi',OLD,'home','dark','hi','')]
def run(j):
    n,(d,now),h,theme,lang,head=j; out=[n]
    with sync_playwright() as p:
        b=p.chromium.launch(); c=b.new_context(viewport={'width':400,'height':780},device_scale_factor=2.5,color_scheme=theme,is_mobile=True,has_touch=True,timezone_id='Asia/Kolkata'); g=c.new_page(); g.clock.set_fixed_time(now)
        g.on('pageerror',lambda e: out.append('ERR '+str(e)))
        g.goto(B+d+'index.html'); g.evaluate("l=>{const s=(k,v)=>localStorage.setItem('ipo-radar:'+k,JSON.stringify(v));s('intro_seen',true);s('lang',l);s('news_hidden','gmp-sebi-2026-12')}",lang)
        g.goto(B+d+'index.html#'+h); g.reload(); g.wait_for_timeout(900)
        if head: g.evaluate("t=>{const e=[...document.querySelectorAll('h2,h3')].find(x=>x.textContent.replace(/\\s+/g,' ').includes(t));window.scrollBy(0,e.getBoundingClientRect().top-82)}",head); g.wait_for_timeout(400)
        f=O+'/screens/'+n+'.png'; g.screenshot(path=f); b.close()
    return out
with ThreadPoolExecutor(5) as e:
    for o in e.map(run,J): print(o)

import os,pathlib
def comp(n):
    fg=n=='feature'; u=pathlib.Path(O,'fg.html' if fg else 'comp.html').resolve().as_uri()+('' if fg else f'?n={n}')
    with sync_playwright() as p:
        b=p.chromium.launch(args=['--allow-file-access-from-files']); g=b.new_page(viewport={'width':1024,'height':500} if fg else {'width':1080,'height':1920}); g.goto(u); g.evaluate('document.fonts.ready'); g.wait_for_timeout(400)
        f=f'{O}/{n}.png'; g.screenshot(path=f); b.close()
    Image.open(f).convert('RGB').save(f,optimize=True); return f,Image.open(f).size,os.path.getsize(f)
with ThreadPoolExecutor(4) as e:
    for o in e.map(comp,[1,2,3,4,5,6,7,'feature']): print(o)
c=Image.new('RGB',(4*480,2*854),'white')
for k in range(7): c.paste(Image.open(f'{O}/{k+1}.png').resize((470,836)),(480*(k%4),846*(k//4)))
c.paste(Image.open(O+'/feature.png').resize((470,229)),(1440,846)); c.save(S+'/F.png')
