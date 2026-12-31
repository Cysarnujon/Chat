import sys,re,xml.etree.ElementTree as ET
mode,path=sys.argv[1],sys.argv[2]
try: root=ET.parse(path).getroot()
except Exception as e: print("sem UI:",e); sys.exit(0)
def center(b):
    x1,y1,x2,y2=map(int,re.findall(r'\d+',b)); return f"{(x1+x2)//2} {(y1+y2)//2}"
if mode=='texts':
    for n in root.iter('node'):
        t=(n.get('text') or '').strip(); d=(n.get('content-desc') or '').strip()
        if t or d: print((t or '['+d+']')[:140].replace('\n',' '))
elif mode=='dump':
    for n in root.iter('node'):
        print(n.get('class'),'|',(n.get('text') or '')[:40],'|',n.get('content-desc'),'|',n.get('clickable'),'|',n.get('bounds'))
else:
    q=sys.argv[3]
    for n in root.iter('node'):
        if q=='EditText' and n.get('class','').endswith('EditText'): print(center(n.get('bounds'))); break
        if q==(n.get('content-desc') or '') or q==(n.get('text') or ''): print(center(n.get('bounds'))); break
