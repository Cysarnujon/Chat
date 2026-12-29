import sys
def varint(n):
    out=b''
    while True:
        b=n&0x7f; n>>=7
        if n: out+=bytes([b|0x80])
        else: return out+bytes([b])
def ld(tag,data): return bytes([tag])+varint(len(data))+data
out=b''
for kv in sys.argv[1:]:
    k,v=kv.split('=',1)
    val=ld(0x2a,v.encode())            # Value.string (field 5)
    entry=ld(0x0a,k.encode())+ld(0x12,val)
    out+=ld(0x0a,entry)
sys.stdout.buffer.write(out)
