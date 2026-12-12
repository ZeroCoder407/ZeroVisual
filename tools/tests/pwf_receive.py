"""Offline regression for receive ordering, buffer capacity and termination.
Compiles real PWF classes and uses an unbound socket; sends no network traffic.
Run: python tools/tests/pwf_receive.py
"""
from pathlib import Path
import subprocess
import tempfile
HARNESS = r'''import com.zerovisual.pwf.PeerLink;
import java.net.*;
import java.nio.ByteBuffer;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
public class ReceiveRegression {
 static void require(boolean b,String s){if(!b)throw new AssertionError(s);}
 static Object field(Object o,String name)throws Exception{Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
 public static void main(String[] args)throws Exception {
  Constructor<?> constructor=PeerLink.class.getDeclaredConstructors()[0];constructor.setAccessible(true);
  DatagramSocket socket=new DatagramSocket((SocketAddress)null){public void send(DatagramPacket packet){}};
  PeerLink link=(PeerLink)constructor.newInstance(socket,Collections.emptyList(),null,null,null,null);
  Field remote=PeerLink.class.getDeclaredField("remote");remote.setAccessible(true);remote.set(link,new InetSocketAddress(InetAddress.getLoopbackAddress(),12345));
  Method data=PeerLink.class.getDeclaredMethod("onData",int.class,ByteBuffer.class);data.setAccessible(true);
  data.invoke(link,1,ByteBuffer.wrap(new byte[]{22}));
  data.invoke(link,0,ByteBuffer.wrap(new byte[]{11}));
  require(link.input().read()==11&&link.input().read()==22,"ordering lost");
  data.invoke(link,0,ByteBuffer.wrap(new byte[]{11}));
  LinkedBlockingQueue<byte[]> queue=(LinkedBlockingQueue<byte[]>)field(link,"delivered");
  require(queue.isEmpty(),"duplicate was delivered");
  require(queue.remainingCapacity()==8193,"queue is not bounded with EOF reserve");
  // Model a stalled local consumer at its resource budget, without generating traffic.
  for(int i=0;i<8192;i++)queue.add(new byte[]{1});
  data.invoke(link,2,ByteBuffer.wrap(new byte[]{33}));
  require((Boolean)field(link,"closed"),"full buffer did not terminate");
  require(socket.isClosed(),"socket leaked");
  require(queue.size()==1&&queue.peek().length==0,"buffer not released / EOF missing");
  require(link.input().read()==-1,"reader was not released");
  System.out.println("PASS: ordering, duplicate suppression, bounded queue, cleanup and EOF");
 }
}
'''
def main():
 repo=Path(__file__).resolve().parents[2]
 with tempfile.TemporaryDirectory(prefix='zv-pwf-test-') as temp:
  base=Path(temp);h=base/'ReceiveRegression.java';h.write_text(HARNESS,encoding='utf-8')
  for version in ['1.16.5','1.21.4','1.21.11','26.3','1.8.9']:
   out=base/version;out.mkdir();src=repo/version/'src/main/java/com/zerovisual/pwf'
   sources=[str(src/(name+'.java')) for name in ['PeerLink','InviteCode','Stun','Upnp']]
   subprocess.run(['javac','-encoding','UTF-8','-d',str(out),str(h),*sources],check=True)
   result=subprocess.run(['java','-cp',str(out),'ReceiveRegression'],check=True,text=True,timeout=15)
   print(version, 'receive regression passed')
if __name__=='__main__':main()
