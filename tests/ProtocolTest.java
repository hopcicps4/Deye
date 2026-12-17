package ua.deyelive;
import java.io.*;
import java.net.*;
import java.util.*;
public class ProtocolTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static byte[] response(byte[] request,int[] values,boolean extra){
        int n=5+2*values.length+(extra?2:0);byte[] b=new byte[27+n];int len=b.length-13;
        b[0]=(byte)0xa5;b[1]=(byte)len;b[2]=(byte)(len>>>8);b[3]=0x10;b[4]=0x15;b[5]=request[5];System.arraycopy(request,7,b,7,4);b[11]=2;b[12]=1;
        int p=25;b[p]=request[26];b[p+1]=3;b[p+2]=(byte)(2*values.length);for(int i=0;i<values.length;i++){b[p+3+2*i]=(byte)(values[i]>>>8);b[p+4+2*i]=(byte)values[i];}
        int j=p+3+2*values.length,c=Solarman.crc(b,p,j-p);b[j]=(byte)c;b[j+1]=(byte)(c>>>8);b[b.length-2]=(byte)Solarman.sum(b);b[b.length-1]=0x15;return b;
    }
    public static void main(String[] args)throws Exception{
        long sn=3123456789L;byte[] r=Solarman.request(sn,19,1,150,42);check(r.length==36&&Solarman.crc(r,26,8)==0&&Solarman.u(r[34])==Solarman.sum(r));
        byte[] documented=java.util.HexFormat.of().parseHex("a517001045bb00b26e3c6a02000000000000000000000000000001030003000575c93915");
        check(Arrays.equals(documented,Solarman.request(0x6a3c6eb2L,0xbb,1,3,5)));
        int[] values=new int[42];values[0]=2305;values[19]=65536-600;values[28]=700;values[34]=87;values[36]=300;values[37]=500;values[40]=65536-140;
        for(boolean extra:new boolean[]{false,true}){byte[] b=response(r,values,extra);check(Arrays.equals(values,Solarman.decode(b,sn,19,1,42)));b[30]^=1;try{Solarman.decode(b,sn,19,1,42);throw new AssertionError("bad checksum accepted");}catch(IOException expected){}}
        try(ServerSocket server=new ServerSocket(0)){Thread mock=new Thread(()->{try(Socket socket=server.accept()){byte[] req=new byte[36];new DataInputStream(socket.getInputStream()).readFully(req);byte[] resp=response(req,values,true);socket.getOutputStream().write(resp,0,7);socket.getOutputStream().flush();socket.getOutputStream().write(resp,7,resp.length-7);socket.getOutputStream().flush();}catch(IOException e){throw new RuntimeException(e);}});mock.start();int[] received=Solarman.read("127.0.0.1",server.getLocalPort(),sn,1,150,42);mock.join();Solarman.Reading v=Solarman.single(received);check(v.soc==87&&v.pv==800&&v.load==700&&v.grid==-600&&v.battery==-140&&Math.abs(v.volts-230.5)<.001);}
        System.out.println("PASS: documented frame, CRC, corrupted response, double CRC, TCP loopback, register decoding");
    }
}