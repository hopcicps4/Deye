package ua.deyelive;
import java.io.*;
import java.net.*;
import java.util.concurrent.ThreadLocalRandom;
final class Solarman {
    static int u(byte b) { return b & 255; }
    static int crc(byte[] b, int offset, int len) {
        int c=0xffff;
        for(int i=offset;i<offset+len;i++) { c ^= u(b[i]); for(int bit=0;bit<8;bit++) c=(c&1)!=0?(c>>>1)^0xa001:c>>>1; }
        return c;
    }
    static int sum(byte[] b) { int s=0; for(int i=1;i<b.length-2;i++) s+=u(b[i]); return s&255; }
    static byte[] request(long serial,int seq,int unit,int start,int count) {
        if(serial<1 || serial>0xffffffffL || unit<1 || unit>247 || count<1 || count>125 || start<0 || start+count>65536) throw new IllegalArgumentException("Неверные параметры Modbus");
        byte[] b=new byte[36];
        b[0]=(byte)0xa5;b[1]=23;b[3]=0x10;b[4]=0x45;b[5]=(byte)seq;
        for(int i=0;i<4;i++) b[7+i]=(byte)(serial >>> (8*i));
        b[11]=2; int p=26;
        b[p]=(byte)unit;b[p+1]=3;b[p+2]=(byte)(start>>>8);b[p+3]=(byte)start;b[p+4]=(byte)(count>>>8);b[p+5]=(byte)count;
        int c=crc(b,p,6);b[p+6]=(byte)c;b[p+7]=(byte)(c>>>8);b[34]=(byte)sum(b);b[35]=0x15;return b;
    }
    static byte[] readFrame(DataInputStream in) throws IOException {
        int skipped=0;
        while(in.readUnsignedByte()!=0xa5) if(++skipped>1024) throw new IOException("Нет заголовка V5");
        int lo=in.readUnsignedByte(),hi=in.readUnsignedByte(),len=lo+(hi<<8);
        if(len<1 || len>1024) throw new IOException("Неверная длина V5");
        byte[] b=new byte[13+len];b[0]=(byte)0xa5;b[1]=(byte)lo;b[2]=(byte)hi;in.readFully(b,3,b.length-3);
        if(u(b[b.length-1])!=0x15 || u(b[b.length-2])!=sum(b)) throw new IOException("Контрольная сумма V5");
        return b;
    }
    static int[] decode(byte[] b,long serial,int seq,int unit,int count) throws IOException {
        if(b.length<13 || u(b[0])!=0xa5 || u(b[b.length-1])!=0x15 || u(b[b.length-2])!=sum(b) || b.length!=13+u(b[1])+256*u(b[2])) throw new IOException("Повреждённый V5");
        if(u(b[3])!=0x10||u(b[4])!=0x15||u(b[5])!=(seq&255)) throw new IOException("Не тот ответ V5");
        long s=0;for(int i=0;i<4;i++) s|=(long)u(b[7+i])<<(8*i);
        if(s!=serial || b.length<32 || u(b[11])!=2) throw new IOException("Не тот логгер или тип кадра");
        int p=25,n=b.length-2-p;
        if(u(b[p])!=unit) throw new IOException("Другой Modbus ID");
        if(u(b[p+1])==0x83) throw new IOException("Modbus exception "+u(b[p+2]));
        int expected=5+2*count;
        if(n==expected+2 && b[p+n-1]==0 && b[p+n-2]==0) n-=2;
        if(n!=expected||u(b[p+1])!=3||u(b[p+2])!=2*count||crc(b,p,n)!=0) throw new IOException("Неверный ответ Modbus");
        int[] result=new int[count];for(int i=0;i<count;i++) result[i]=(u(b[p+3+2*i])<<8)|u(b[p+4+2*i]);return result;
    }
    static int[] read(String ip,int port,long serial,int unit,int start,int count) throws IOException {
        int seq=ThreadLocalRandom.current().nextInt(256);
        try(Socket socket=new Socket()) {
            socket.connect(new InetSocketAddress(ip,port),2500);socket.setSoTimeout(3500);
            socket.getOutputStream().write(request(serial,seq,unit,start,count));socket.getOutputStream().flush();
            DataInputStream in=new DataInputStream(socket.getInputStream());
            for(int attempt=0;attempt<3;attempt++) { byte[] b=readFrame(in); if(u(b[3])==0x10&&u(b[4])==0x15&&u(b[5])==seq) return decode(b,serial,seq,unit,count); }
            throw new IOException("Нет ответа Modbus");
        }
    }
    static final class Reading {
        int soc, pv, load, grid, battery; double volts; long time;
        Reading(int soc,int pv,int load,int grid,int battery,double volts) { this.soc=soc;this.pv=pv;this.load=load;this.grid=grid;this.battery=battery;this.volts=volts;this.time=System.currentTimeMillis(); }
    }
    static Reading single(int[] r) throws IOException {
        if(r.length!=42) throw new IOException("Размер блока 1PH");
        int soc=r[184-150];double v=r[0]*0.1;
        if(soc>100||v>350) throw new IOException("Неправдоподобные данные — проверьте профиль");
        return new Reading(soc,r[186-150]+r[187-150],(short)r[178-150],(short)r[169-150],(short)r[190-150],v);
    }
}